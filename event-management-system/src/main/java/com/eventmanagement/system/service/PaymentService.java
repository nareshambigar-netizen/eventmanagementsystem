package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.PaymentResponse;
import com.eventmanagement.system.dto.RazorpayOrderResponse;
import com.eventmanagement.system.dto.RazorpayPaymentVerificationRequest;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Notification;
import com.eventmanagement.system.entity.Payment;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.entity.User;

import com.eventmanagement.system.repository.NotificationRepository;
import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.PaymentRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.razorpay.Order;
import com.razorpay.RazorpayException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.math.RoundingMode;

@Service
public class PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final RazorpayService razorpayService;
    private final EmailService emailService;
    private final NotificationPushPublisher notificationPushPublisher;

    public PaymentService(
            PaymentRepository paymentRepository,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            RazorpayService razorpayService,
            EmailService emailService,
            NotificationPushPublisher notificationPushPublisher) {

        this.paymentRepository = paymentRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.razorpayService = razorpayService;
        this.emailService = emailService;
        this.notificationPushPublisher = notificationPushPublisher;
    }

    // =========================================================
    // 1. INITIATE PAYMENT
    // =========================================================

    @Transactional(noRollbackFor = RazorpayOrderCreationException.class)
    public RazorpayOrderResponse initiatePayment(Long registrationId, String email) {

        User user = getUserByEmail(email);

        Registration registration = registrationRepository
                .findByRegistrationIdAndUser_UserId(
                        registrationId,
                        user.getUserId())
                .orElseThrow(() ->
                        new RuntimeException(
                                "Registration not found for this user"));

        Event event = eventRepository.findByIdForUpdate(
                        registration.getEvent().getEventId())
                .orElseThrow(() -> new RuntimeException("Event not found"));

        if (!"PAYMENT_PENDING".equalsIgnoreCase(registration.getRegistrationStatus())) {
            throw new RuntimeException(
                    "Only pending paid-event registrations can be paid");
        }

        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new RuntimeException("Only participants can make payments");
        }

        LocalDateTime now = LocalDateTime.now();
        if (!"UPCOMING".equalsIgnoreCase(event.getEventStatus())
                || event.getRegistrationStart() == null
                || event.getRegistrationEnd() == null
                || now.isBefore(event.getRegistrationStart())
                || now.isAfter(event.getRegistrationEnd())) {
            throw new RuntimeException("Registration is not open for this event");
        }

        LocalDateTime expiry = now.minusMinutes(15);
        boolean reservationActive = registration.getRegistrationDate() != null
                && !registration.getRegistrationDate().isBefore(expiry);
        long registeredSeats = registrationRepository
                .countByEvent_EventIdAndRegistrationStatus(event.getEventId(), "REGISTERED");
        long activePendingSeats = registrationRepository
                .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                        event.getEventId(), "PAYMENT_PENDING", expiry);
        if (reservationActive
                ? registeredSeats + activePendingSeats > event.getCapacity()
                : registeredSeats + activePendingSeats >= event.getCapacity()) {
            throw new RuntimeException("Sorry, this event is full");
        }
        registration.setRegistrationDate(now);
        registrationRepository.save(registration);

        if (!"PAID".equalsIgnoreCase(event.getEventType())) {
            throw new RuntimeException(
                    "Payment is not required for a free event");
        }

        BigDecimal amount = event.getRegistrationFee();

        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) {
            throw new RuntimeException(
                    "Razorpay requires a paid event fee of at least INR 1.00");
        }

        long amountInPaise;
        try {
            amountInPaise = amount.setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2).longValueExact();
        } catch (ArithmeticException ex) {
            throw new RuntimeException("Event fee must be a valid INR amount", ex);
        }

        Payment payment = paymentRepository
                .findFirstByRegistration_RegistrationIdOrderByCreatedAtDesc(registrationId)
                .filter(p -> "PENDING".equalsIgnoreCase(p.getPaymentStatus())
                        && p.getRazorpayOrderId() != null)
                .orElse(null);

        if (payment != null && payment.getCreatedAt() != null
                && payment.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(15))) {
            return toOrderResponse(payment, amountInPaise);
        }

        if (payment == null) {
            payment = new Payment();
            payment.setRegistration(registration);
            payment.setAmount(amount);
            payment.setPaymentStatus("PENDING");
            payment.setCreatedAt(LocalDateTime.now());
            payment.setRefundStatus("NOT_REQUESTED");
        } else {
            payment.setPaymentStatus("FAILED");
            paymentRepository.save(payment);
            payment = new Payment();
            payment.setRegistration(registration);
            payment.setAmount(amount);
            payment.setPaymentStatus("PENDING");
            payment.setCreatedAt(LocalDateTime.now());
            payment.setRefundStatus("NOT_REQUESTED");
        }

        Payment savedPayment = paymentRepository.saveAndFlush(payment);
        try {
            Order order = razorpayService.createOrder(amountInPaise,
                    "payment_" + savedPayment.getPaymentId(),
                    event.getEventName());
            savedPayment.setRazorpayOrderId(order.get("id").toString());
            savedPayment.setPaymentMethod("RAZORPAY");
            return toOrderResponse(paymentRepository.save(savedPayment), amountInPaise);
        } catch (RazorpayException ex) {
            savedPayment.setPaymentStatus("FAILED");
            paymentRepository.save(savedPayment);
            throw new RazorpayOrderCreationException("Could not create Razorpay order", ex);
        }
    }

    private static class RazorpayOrderCreationException extends RuntimeException {
        private RazorpayOrderCreationException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private RazorpayOrderResponse toOrderResponse(Payment payment, long amountInPaise) {
        Registration registration = payment.getRegistration();
        User participant = registration.getUser();
        return new RazorpayOrderResponse(payment.getPaymentId(),
                registration.getRegistrationId(), payment.getRazorpayOrderId(),
                razorpayService.getKeyId(), amountInPaise, "INR",
                registration.getEvent().getEventName(), participant.getName(),
                participant.getEmail(), participant.getMobile());
    }

    @Transactional
    public PaymentResponse verifyPayment(RazorpayPaymentVerificationRequest request, String email) {
        if (request == null || isBlank(request.getRazorpayOrderId())
                || isBlank(request.getRazorpayPaymentId()) || isBlank(request.getRazorpaySignature())) {
            throw new RuntimeException("Razorpay order, payment, and signature are required");
        }
        User user = getUserByEmail(email);
        Payment payment = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new RuntimeException("Payment order not found"));
        Registration registration = payment.getRegistration();
        if (!registration.getUser().getUserId().equals(user.getUserId())) {
            throw new RuntimeException("Payment order not found");
        }
        try {
            if (!razorpayService.verifyPaymentSignature(request.getRazorpayOrderId(),
                    request.getRazorpayPaymentId(), request.getRazorpaySignature())) {
                throw new RuntimeException("Razorpay payment signature is invalid");
            }
        } catch (RazorpayException ex) {
            throw new RuntimeException("Could not verify Razorpay payment signature", ex);
        }
        long expectedPaise = payment.getAmount().setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2).longValueExact();
        try {
            if (!razorpayService.isPaymentCaptured(request.getRazorpayPaymentId(),
                    request.getRazorpayOrderId(), expectedPaise)) {
                throw new RuntimeException("Razorpay has not captured the expected payment");
            }
        } catch (RazorpayException ex) {
            throw new RuntimeException("Could not verify payment with Razorpay", ex);
        }
        return recordCapturedPayment(request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(), expectedPaise, "INR", "captured");
    }

    @Transactional
    public PaymentResponse recordCapturedPayment(
            String orderId, String paymentId, long amountInPaise,
            String currency, String providerStatus) {
        Payment paymentSnapshot = paymentRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));
        Registration registrationSnapshot = paymentSnapshot.getRegistration();

        // All seat changes and payment capture paths lock the event first.
        Event event = eventRepository.findByIdForUpdate(
                        registrationSnapshot.getEvent().getEventId())
                .orElseThrow(() -> new RuntimeException("Event not found"));
        Payment payment = paymentRepository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));
        Registration registration = payment.getRegistration();
        User participant = registration.getUser();

        if ("SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {
            if (paymentId.equals(payment.getTransactionId())) {
                return convertToResponse(payment);
            }
            throw new RuntimeException("Payment order has already been captured with another transaction");
        }
        if (!"PENDING".equalsIgnoreCase(payment.getPaymentStatus())
                && !"FAILED".equalsIgnoreCase(payment.getPaymentStatus())) {
            throw new RuntimeException("Payment is not eligible for capture reconciliation");
        }

        long expectedPaise = payment.getAmount().setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2).longValueExact();
        if (!"captured".equalsIgnoreCase(providerStatus)
                || !"INR".equalsIgnoreCase(currency)
                || amountInPaise != expectedPaise) {
            throw new RuntimeException("Captured payment details do not match the Razorpay order");
        }

        payment.setPaymentStatus("SUCCESS");
        payment.setTransactionId(paymentId);
        payment.setPaymentDate(LocalDateTime.now());

        boolean eligibleToRegister = "PAYMENT_PENDING".equalsIgnoreCase(
                registration.getRegistrationStatus())
                && !"CANCELLED".equalsIgnoreCase(event.getEventStatus());

        if (eligibleToRegister) {
            LocalDateTime expiry = LocalDateTime.now().minusMinutes(15);
            boolean reservationActive = registration.getRegistrationDate() != null
                    && !registration.getRegistrationDate().isBefore(expiry);
            long registered = registrationRepository
                    .countByEvent_EventIdAndRegistrationStatus(event.getEventId(), "REGISTERED");
            long activePending = registrationRepository
                    .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                            event.getEventId(), "PAYMENT_PENDING", expiry);
            boolean capacityAvailable = reservationActive
                    ? registered + activePending <= event.getCapacity()
                    : registered + activePending < event.getCapacity();
            eligibleToRegister = capacityAvailable;
        }

        if (eligibleToRegister) {
            registration.setRegistrationStatus("REGISTERED");
            registration.setRegistrationDate(LocalDateTime.now());
            registrationRepository.save(registration);
            createRegistrationNotification(participant, event);
            sendRegistrationEmailAfterCommit(participant, event,
                    registration.getRegistrationId());
        } else {
            if ("PAYMENT_PENDING".equalsIgnoreCase(registration.getRegistrationStatus())) {
                registration.setRegistrationStatus("CANCELLED");
                registrationRepository.save(registration);
            }
            payment.setRefundStatus("REQUESTED");
            payment.setRefundAmount(payment.getAmount());
            payment.setRefundRequestedAt(LocalDateTime.now());
            payment.setRefundReason("Payment was captured after the registration was cancelled or its reserved seat was no longer available.");
            createRefundNotification(participant, event,
                    "Your payment was captured, but the event seat could not be confirmed. A refund request was created for admin review.");
        }

        paymentRepository.save(payment);
        createPaymentNotification(participant, event, payment, true);
        sendPaymentStatusEmailAfterCommit(participant, event, payment, true);
        return convertToResponse(payment);
    }

    @Transactional
    public PaymentResponse recordFailedPayment(
            String orderId, String paymentId, long amountInPaise,
            String currency, String providerStatus) {
        Payment snapshot = paymentRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));
        Event event = eventRepository.findByIdForUpdate(
                        snapshot.getRegistration().getEvent().getEventId())
                .orElseThrow(() -> new RuntimeException("Event not found"));
        Payment payment = paymentRepository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));

        if ("SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())
                || "FAILED".equalsIgnoreCase(payment.getPaymentStatus())) {
            return convertToResponse(payment);
        }
        if (!"PENDING".equalsIgnoreCase(payment.getPaymentStatus())) {
            throw new RuntimeException("Payment is not eligible for failed-payment reconciliation");
        }
        long expectedPaise = payment.getAmount().setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2).longValueExact();
        if (!"failed".equalsIgnoreCase(providerStatus)
                || !"INR".equalsIgnoreCase(currency)
                || amountInPaise != expectedPaise) {
            throw new RuntimeException("Failed payment details do not match the Razorpay order");
        }

        payment.setPaymentStatus("FAILED");
        payment.setTransactionId(paymentId);
        paymentRepository.save(payment);
        createPaymentNotification(payment.getRegistration().getUser(), event, payment, false);
        sendPaymentStatusEmailAfterCommit(payment.getRegistration().getUser(), event, payment, false);
        return convertToResponse(payment);
    }

    @Transactional
    public PaymentResponse reconcilePendingRegistration(Long registrationId, String email) {
        User user = getUserByEmail(email);
        Registration registration = registrationRepository
                .findByRegistrationIdAndUser_UserId(registrationId, user.getUserId())
                .orElseThrow(() -> new RuntimeException("Registration not found for this user"));
        Payment payment = paymentRepository
                .findFirstByRegistration_RegistrationIdOrderByCreatedAtDesc(registrationId)
                .orElseThrow(() -> new RuntimeException("No Razorpay payment order found for this registration"));
        if ("SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {
            return convertToResponse(payment);
        }
        if (payment.getRazorpayOrderId() == null || payment.getRazorpayOrderId().isBlank()) {
            throw new RuntimeException("This registration does not have an active Razorpay order yet");
        }
        return reconcilePaidOrder(payment.getRazorpayOrderId());
    }

    @Transactional
    public PaymentResponse reconcilePaidOrder(String orderId) {
        try {
            com.razorpay.Payment captured = razorpayService.fetchCapturedPaymentForOrder(orderId);
            if (captured == null) {
                throw new RuntimeException("Razorpay reports a paid order but no captured payment was found");
            }
            return recordCapturedPayment(
                    orderId,
                    String.valueOf(captured.get("id")),
                    ((Number) captured.get("amount")).longValue(),
                    String.valueOf(captured.get("currency")),
                    String.valueOf(captured.get("status")));
        } catch (RazorpayException ex) {
            throw new RuntimeException("Could not reconcile paid order with Razorpay", ex);
        }
    }

    private boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }

    private void sendRegistrationEmailAfterCommit(User participant, Event event, Long registrationId) {
        Runnable sendEmail = () -> {
            try {
                emailService.sendRegistrationEmail(participant.getEmail(), participant.getName(),
                        event.getEventName());
            } catch (Exception ex) {
                logger.error("Payment was verified for registration {}, but confirmation email failed",
                        registrationId, ex);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendEmail.run();
                }
            });
        } else {
            sendEmail.run();
        }
    }

    private void sendPaymentStatusEmailAfterCommit(User participant, Event event, Payment payment, boolean success) {
        Runnable sendEmail = () -> {
            try {
                emailService.sendPaymentEmail(participant.getEmail(), participant.getName(),
                        event.getEventName(), payment.getAmount().toPlainString(), success);
            } catch (Exception ex) {
                logger.error("Payment status {} was saved for payment {}, but email delivery failed",
                        success ? "success" : "failure", payment.getPaymentId(), ex);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { sendEmail.run(); }
            });
        } else sendEmail.run();
    }

    private void createRegistrationNotification(User user, Event event) {
        String message = "You have successfully registered for " + event.getEventName() + ".";
        boolean exists = notificationRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId())
                .stream().anyMatch(n -> "REGISTRATION".equalsIgnoreCase(n.getNotificationType())
                        && n.getEvent() != null && n.getEvent().getEventId().equals(event.getEventId())
                        && message.equals(n.getMessage()));
        if (exists) return;
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType("REGISTRATION");
        notification.setMessage(message);
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);
    }

    // =========================================================
    // 2. GET LOGGED-IN PARTICIPANT'S PAYMENTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(String email) {

        User user = getUserByEmail(email);

        return paymentRepository
                .findByRegistration_User_UserId(user.getUserId())
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // =========================================================
    // 4. CREATE NOTIFICATION FOR EXISTING PAYMENT
    // =========================================================

    @Transactional
    public String createNotificationForExistingPayment(
            Long paymentId,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        Registration registration = payment.getRegistration();

        if (!registration.getUser().getUserId()
                .equals(user.getUserId())) {
            throw new RuntimeException("Payment not found");
        }

        String status = payment.getPaymentStatus();

        if (!"SUCCESS".equalsIgnoreCase(status)
                && !"FAILED".equalsIgnoreCase(status)) {
            throw new RuntimeException(
                    "Only successful or failed payments can generate notifications");
        }

        Event event = registration.getEvent();

        String message;

        if ("SUCCESS".equalsIgnoreCase(status)) {
            message = "Your payment of ₹" + payment.getAmount()
                    + " for " + event.getEventName()
                    + " was successful.";
        } else {
            message = "Your payment for " + event.getEventName()
                    + " failed. Please try again or contact support.";
        }

        boolean alreadyExists = notificationRepository
                .findByUser_UserIdOrderByCreatedAtDesc(user.getUserId())
                .stream()
                .anyMatch(notification ->
                        "PAYMENT".equalsIgnoreCase(
                                notification.getNotificationType())
                        && notification.getEvent() != null
                        && notification.getEvent().getEventId()
                                .equals(event.getEventId())
                        && message.equals(notification.getMessage()));

        if (alreadyExists) {
            return "A matching payment notification already exists.";
        }

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType("PAYMENT");
        notification.setMessage(message);
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());

        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);

        return "Payment notification created successfully.";
    }

    // =========================================================
    // 5. PARTICIPANT REQUESTS A REFUND
    // =========================================================

    @Transactional
    public PaymentResponse requestRefund(
            Long paymentId,
            String reason,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        Registration registration = payment.getRegistration();

        // A participant can request a refund only for their payment.
        if (!registration.getUser().getUserId()
                .equals(user.getUserId())) {
            throw new RuntimeException("Payment not found");
        }

        // Only successful payments are eligible.
        if (!"SUCCESS".equalsIgnoreCase(
                payment.getPaymentStatus())) {
            throw new RuntimeException(
                    "Only successful payments can be refunded");
        }

        String refundStatus = normalizeRefundStatus(
                payment.getRefundStatus());

        if ("SUCCESS".equals(refundStatus)) {
            throw new RuntimeException(
                    "This payment has already been refunded");
        }

        if ("REQUESTED".equals(refundStatus)
                || "PROCESSING".equals(refundStatus)) {
            throw new RuntimeException(
                    "A refund request already exists for this payment");
        }

        if ("REJECTED".equals(refundStatus)) {
            throw new RuntimeException(
                    "This refund request was rejected. Contact support before requesting again");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException(
                    "Please provide a reason for the refund");
        }

        if (reason.trim().length() > 500) {
            throw new RuntimeException(
                    "Refund reason cannot exceed 500 characters");
        }

        payment.setRefundStatus("REQUESTED");
        payment.setRefundAmount(payment.getAmount());
        payment.setRefundRequestedAt(LocalDateTime.now());
        payment.setRefundDate(null);
        payment.setRefundTransactionId(null);
        payment.setRefundReason(reason.trim());

        Payment savedPayment = paymentRepository.save(payment);

        createRefundNotification(
                registration.getUser(),
                registration.getEvent(),
                "Your refund request for "
                        + registration.getEvent().getEventName()
                        + " has been submitted. The request is awaiting review.");

        return convertToResponse(savedPayment);
    }

    // =========================================================
    // 6. PARTICIPANT CHECKS THEIR REFUND STATUS
    // =========================================================

    @Transactional(readOnly = true)
    public PaymentResponse getMyRefundStatus(
            Long paymentId,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        if (!payment.getRegistration().getUser().getUserId()
                .equals(user.getUserId())) {
            throw new RuntimeException("Payment not found");
        }

        return convertToResponse(payment);
    }

    // =========================================================
    // 6B. ADMIN VIEWS ALL PAYMENTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments(String adminEmail) {
        requireAdmin(adminEmail);
        return paymentRepository.findAll()
                .stream()
                .sorted((a, b) -> {
                    if (a.getPaymentDate() == null) return 1;
                    if (b.getPaymentDate() == null) return -1;
                    return b.getPaymentDate().compareTo(a.getPaymentDate());
                })
                .map(this::convertToResponse)
                .toList();
    }

    // =========================================================
    // 7. ADMIN VIEWS ALL REFUND REQUESTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllRefundRequests(
            String adminEmail) {

        requireAdmin(adminEmail);

        return paymentRepository.findAll()
                .stream()
                .filter(payment -> {
                    String status = normalizeRefundStatus(
                            payment.getRefundStatus());

                    return "REQUESTED".equals(status)
                            || "PROCESSING".equals(status)
                            || "SUCCESS".equals(status)
                            || "REJECTED".equals(status);
                })
                .map(this::convertToResponse)
                .toList();
    }

    // =========================================================
    // 8. ADMIN STARTS REFUND PROCESSING
    // =========================================================

    @Transactional
    public PaymentResponse processRefund(
            Long paymentId,
            String adminEmail) {

        requireAdmin(adminEmail);

        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        if (!"SUCCESS".equalsIgnoreCase(
                payment.getPaymentStatus())) {
            throw new RuntimeException(
                    "Only successful payments can be refunded");
        }

        String refundStatus = normalizeRefundStatus(
                payment.getRefundStatus());

        if ("SUCCESS".equals(refundStatus)) {
            throw new RuntimeException(
                    "This payment has already been refunded");
        }

        if (!"REQUESTED".equals(refundStatus)) {
            throw new RuntimeException(
                    "Only requested refunds can be processed");
        }

        String gatewayPaymentId = payment.getTransactionId();
        if (gatewayPaymentId == null || gatewayPaymentId.isBlank()) {
            throw new RuntimeException(
                    "This payment has no Razorpay payment id, so it cannot be refunded or marked successful by hand");
        }

        long paise = payment.getAmount().movePointRight(2).longValue();
        com.razorpay.Refund gatewayRefund;
        try {
            gatewayRefund = razorpayService.refundCapturedPayment(gatewayPaymentId, paise);
        } catch (Exception ex) {
            throw new RuntimeException("Razorpay did not create the refund: " + ex.getMessage());
        }

        String gatewayStatus = String.valueOf(gatewayRefund.get("status"));
        payment.setRefundTransactionId(String.valueOf(gatewayRefund.get("id")));
        payment.setRefundAmount(payment.getAmount());
        if ("processed".equalsIgnoreCase(gatewayStatus)) {
            payment.setRefundStatus("SUCCESS");
            payment.setRefundDate(LocalDateTime.now());
        } else {
            payment.setRefundStatus("PROCESSING");
        }

        Payment savedPayment = paymentRepository.save(payment);

        createRefundNotification(
                payment.getRegistration().getUser(),
                payment.getRegistration().getEvent(),
                "processed".equalsIgnoreCase(gatewayStatus)
                        ? "Your refund of ₹" + payment.getRefundAmount()
                            + " for " + payment.getRegistration().getEvent().getEventName()
                            + " was completed by Razorpay. Reference: " + payment.getRefundTransactionId()
                        : "Your refund request for "
                            + payment.getRegistration().getEvent().getEventName()
                            + " was sent to Razorpay and is processing. Reference: "
                            + payment.getRefundTransactionId());

        return convertToResponse(savedPayment);
    }

    // =========================================================
    // 9. ADMIN CONFIRMS A VERIFIED REFUND
    // =========================================================

    @Transactional
    public PaymentResponse completeRefund(
            Long paymentId,
            String refundTransactionId,
            String adminEmail) {

        requireAdmin(adminEmail);

        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        if (payment.getTransactionId() == null || payment.getRefundTransactionId() == null) {
            throw new RuntimeException("This refund has not been created on Razorpay yet");
        }

        com.razorpay.Refund gatewayRefund;
        try {
            gatewayRefund = razorpayService.fetchRefund(payment.getTransactionId(), payment.getRefundTransactionId());
        } catch (Exception ex) {
            throw new RuntimeException("Could not verify the refund with Razorpay: " + ex.getMessage());
        }

        String gatewayStatus = String.valueOf(gatewayRefund.get("status"));
        if ("processed".equalsIgnoreCase(gatewayStatus)) {
            payment.setRefundStatus("SUCCESS");
            payment.setRefundAmount(payment.getAmount());
            payment.setRefundDate(LocalDateTime.now());
        } else if ("failed".equalsIgnoreCase(gatewayStatus)) {
            payment.setRefundStatus("REJECTED");
            payment.setRefundReason("Razorpay reported the refund as failed");
        } else {
            payment.setRefundStatus("PROCESSING");
        }

        Payment savedPayment = paymentRepository.save(payment);
        if ("SUCCESS".equals(savedPayment.getRefundStatus())) {
            createRefundNotification(
                    payment.getRegistration().getUser(),
                    payment.getRegistration().getEvent(),
                    "Your refund of ₹" + payment.getRefundAmount()
                            + " for "
                            + payment.getRegistration().getEvent().getEventName()
                            + " is complete on Razorpay. Reference: "
                            + payment.getRefundTransactionId());
        }
        return convertToResponse(savedPayment);
    }

    // =========================================================
    // 10. ADMIN REJECTS A REFUND REQUEST
    // =========================================================

    @Transactional
    public PaymentResponse rejectRefund(
            Long paymentId,
            String rejectionReason,
            String adminEmail) {

        requireAdmin(adminEmail);

        if (rejectionReason == null
                || rejectionReason.trim().isEmpty()) {
            throw new RuntimeException(
                    "A reason for rejecting the refund is required");
        }

        if (rejectionReason.trim().length() > 500) {
            throw new RuntimeException(
                    "Rejection reason cannot exceed 500 characters");
        }

        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new RuntimeException("Payment not found"));

        String refundStatus = normalizeRefundStatus(
                payment.getRefundStatus());

        if (!"REQUESTED".equals(refundStatus)) {
            throw new RuntimeException(
                    "Only pending refund requests can be rejected");
        }

        payment.setRefundStatus("REJECTED");
        payment.setRefundReason(
                rejectionReason.trim());

        Payment savedPayment = paymentRepository.save(payment);

        createRefundNotification(
                payment.getRegistration().getUser(),
                payment.getRegistration().getEvent(),
                "Your refund request for "
                        + payment.getRegistration().getEvent().getEventName()
                        + " was rejected. Reason: "
                        + rejectionReason.trim());

        return convertToResponse(savedPayment);
    }

    // =========================================================
    // 11. CREATE PAYMENT NOTIFICATION
    // =========================================================

    private void createPaymentNotification(
            User user,
            Event event,
            Payment payment,
            boolean succeed) {

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType("PAYMENT");
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());

        if (succeed) {
            notification.setMessage(
                    "Your payment of ₹" + payment.getAmount()
                            + " for " + event.getEventName()
                            + " was successful.");
        } else {
            notification.setMessage(
                    "Your payment for " + event.getEventName()
                            + " failed. Please try again or contact support.");
        }

        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);
    }

    // =========================================================
    // 12. CREATE REFUND NOTIFICATION
    // =========================================================

    private void createRefundNotification(
            User user,
            Event event,
            String message) {

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType("REFUND");
        notification.setMessage(message);
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());

        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);
    }

    // =========================================================
    // 13. VERIFY ADMIN ROLE
    // =========================================================

    private void requireAdmin(String email) {

        User user = getUserByEmail(email);

        if (user.getRole() == null
                || !"ADMIN".equalsIgnoreCase(user.getRole().trim())
                || !"PLATFORM".equalsIgnoreCase(user.getAdminScope())) {
            throw new RuntimeException("Platform administrator access is required");
        }
    }

    // =========================================================
    // 14. FIND USER
    // =========================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));
    }

    // =========================================================
    // 15. NORMALIZE REFUND STATUS
    // =========================================================

    private String normalizeRefundStatus(String status) {

        if (status == null || status.trim().isEmpty()) {
            return "NOT_REQUESTED";
        }

        return status.trim().toUpperCase(Locale.ROOT);
    }

    // =========================================================
    // 16. CONVERT PAYMENT ENTITY TO RESPONSE
    // =========================================================

    private PaymentResponse convertToResponse(Payment payment) {

        Registration registration = payment.getRegistration();
        Event event = registration.getEvent();

        PaymentResponse response = new PaymentResponse(
                payment.getPaymentId(),
                registration.getRegistrationId(),
                event.getEventId(),
                event.getEventName(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getPaymentStatus(),
                payment.getTransactionId(),
                payment.getPaymentDate(),
                payment.getCreatedAt()
        );

        response.setRefundStatus(
                normalizeRefundStatus(payment.getRefundStatus()));

        response.setRefundAmount(payment.getRefundAmount());
        response.setRefundDate(payment.getRefundDate());
        response.setRefundTransactionId(
                payment.getRefundTransactionId());
        response.setRefundRequestedAt(
                payment.getRefundRequestedAt());
        response.setRefundReason(payment.getRefundReason());
        response.setRazorpayOrderId(payment.getRazorpayOrderId());

        return response;
    }
}
