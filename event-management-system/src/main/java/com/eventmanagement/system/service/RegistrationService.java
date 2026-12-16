
package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.EventAvailabilityResponse;
import com.eventmanagement.system.dto.RegistrationResponse;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Notification;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.entity.User;

import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.NotificationRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class RegistrationService {

    private static final Logger logger =
            LoggerFactory.getLogger(RegistrationService.class);

    private static final int PENDING_PAYMENT_MINUTES = 15;

    private final RegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final NotificationPushPublisher notificationPushPublisher;

    public RegistrationService(
            RegistrationRepository registrationRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            EmailService emailService,
            NotificationPushPublisher notificationPushPublisher) {

        this.registrationRepository = registrationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.emailService = emailService;
        this.notificationPushPublisher = notificationPushPublisher;
    }

    // =========================================================
    // 1. REGISTER FOR AN EVENT (Individual or Group)
    // =========================================================

    @Transactional
    public RegistrationResponse registerForEvent(
            Long eventId,
            String email) {
        return registerForEvent(eventId, false, null, 1, null, email);
    }

    @Transactional
    public RegistrationResponse registerForEvent(
            Long eventId,
            Boolean isGroup,
            String teamName,
            Integer teamSize,
            String teamMembers,
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new RuntimeException(
                    "Only participants can register for events");
        }

        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() ->
                        new RuntimeException("Event not found"));

        LocalDateTime now = LocalDateTime.now();

        validateEventRegistration(event, now);

        String eventType = event.getEventType();

        boolean paidEvent = "PAID".equalsIgnoreCase(eventType);
        boolean freeEvent = "FREE".equalsIgnoreCase(eventType);

        if (!paidEvent && !freeEvent) {
            throw new RuntimeException(
                    "Invalid event type");
        }

        if (paidEvent) {
            BigDecimal fee = event.getRegistrationFee();

            if (fee == null || fee.compareTo(BigDecimal.ONE) < 0) {
                throw new RuntimeException(
                        "Paid event fees must be at least INR 1.00");
            }
        }

        // Check for an existing registration.
        Registration existing = registrationRepository
                .findByUser_UserIdAndEvent_EventId(
                        user.getUserId(),
                        eventId)
                .orElse(null);

        if (existing != null) {

            String existingStatus =
                    existing.getRegistrationStatus();

            if ("REGISTERED".equalsIgnoreCase(existingStatus)) {
                throw new RuntimeException(
                        "You have already registered for this event");
            }

            if ("CANCELLED".equalsIgnoreCase(existingStatus)) {
                throw new RuntimeException(
                        "This registration was cancelled. "
                                + "Please contact support if you need to register again.");
            }

            if ("PAYMENT_PENDING".equalsIgnoreCase(existingStatus)) {

                if (!paidEvent) {
                    throw new RuntimeException(
                            "An existing pending registration was found");
                }

                LocalDateTime expiryTime =
                        now.minusMinutes(PENDING_PAYMENT_MINUTES);

                boolean pendingStillActive =
                        existing.getRegistrationDate() != null
                        && !existing.getRegistrationDate()
                                .isBefore(expiryTime);

                // An active pending registration already reserves a seat.
                if (!pendingStillActive) {
                    checkAvailableCapacity(eventId, event.getCapacity(), now);
                }

                // Refresh the 15-minute payment window.
                existing.setRegistrationDate(now);
                if (Boolean.TRUE.equals(isGroup)) {
                    existing.setIsGroupRegistration(true);
                    existing.setTeamName(teamName);
                    existing.setTeamSize(teamSize != null && teamSize > 1 ? teamSize : 1);
                    existing.setTeamMembers(teamMembers);
                }

                Registration saved =
                        registrationRepository.save(existing);

                return toRegistrationResponse(saved);
            }

            throw new RuntimeException(
                    "Your existing registration has an unsupported status");
        }

        // A new registration must have an available seat.
        checkAvailableCapacity(eventId, event.getCapacity(), now);

        Registration registration = new Registration();

        registration.setUser(user);
        registration.setEvent(event);
        registration.setRegistrationDate(now);
        registration.setCreatedAt(now);

        if (Boolean.TRUE.equals(isGroup)) {
            registration.setIsGroupRegistration(true);
            registration.setTeamName(teamName != null && !teamName.isBlank() ? teamName.trim() : "Team " + user.getName());
            registration.setTeamSize(teamSize != null && teamSize > 1 ? teamSize : 2);
            registration.setTeamMembers(teamMembers);
        } else {
            registration.setIsGroupRegistration(false);
            registration.setTeamSize(1);
        }

        if (paidEvent) {

            // Paid event: wait for verified Razorpay payment.
            registration.setRegistrationStatus("PAYMENT_PENDING");

            Registration saved =
                    registrationRepository.save(registration);

            return toRegistrationResponse(saved);
        }

        // Free event: confirm immediately.
        registration.setRegistrationStatus("REGISTERED");

        Registration saved =
                registrationRepository.save(registration);

        sendRegistrationConfirmation(user, event, saved);

        return toRegistrationResponse(saved);
    }

    // =========================================================
    // 2. VALIDATE EVENT REGISTRATION WINDOW
    // =========================================================

    private void validateEventRegistration(
            Event event,
            LocalDateTime now) {

        if (!"APPROVED".equalsIgnoreCase(event.getApprovalStatus())) {
            throw new RuntimeException("This event is awaiting organizer/admin approval");
        }

        if (!"UPCOMING".equalsIgnoreCase(
                event.getEventStatus())) {

            throw new RuntimeException(
                    "This event is not available for registration");
        }

        if (event.getRegistrationStart() == null
                || event.getRegistrationEnd() == null
                || now.isBefore(event.getRegistrationStart())
                || now.isAfter(event.getRegistrationEnd())) {

            throw new RuntimeException(
                    "Registration is not open for this event");
        }
    }

    // =========================================================
    // 3. CHECK EVENT CAPACITY
    // =========================================================

    private void checkAvailableCapacity(
            Long eventId,
            Integer capacity,
            LocalDateTime now) {

        if (capacity == null || capacity <= 0) {
            throw new RuntimeException(
                    "Invalid event capacity");
        }

        long registeredCount =
                registrationRepository
                        .countByEvent_EventIdAndRegistrationStatus(
                                eventId,
                                "REGISTERED");

        LocalDateTime expiryTime =
                now.minusMinutes(PENDING_PAYMENT_MINUTES);

        long activePendingCount =
                registrationRepository
                        .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                                eventId,
                                "PAYMENT_PENDING",
                                expiryTime);

        long occupiedSeats =
                registeredCount + activePendingCount;

        if (occupiedSeats >= capacity) {
            throw new RuntimeException(
                    "Sorry, this event is full");
        }
    }

    // =========================================================
    // 4. SEND REGISTRATION CONFIRMATION
    // =========================================================

    private void sendRegistrationConfirmation(
            User user,
            Event event,
            Registration registration) {

        LocalDateTime now = LocalDateTime.now();

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType("REGISTRATION");
        notification.setMessage(
                "You have successfully registered for "
                        + event.getEventName() + ".");
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(now);

        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);

        try {
            emailService.sendRegistrationEmail(
                    user.getEmail(),
                    user.getName(),
                    event.getEventName()
            );
        } catch (Exception ex) {
            logger.error(
                    "Registration {} was saved, but the "
                            + "confirmation email failed.",
                    registration.getRegistrationId(),
                    ex
            );
        }
    }

    // =========================================================
    // 5. VIEW LOGGED-IN PARTICIPANT REGISTRATIONS
    // =========================================================

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getMyRegistrations(
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return registrationRepository
                .findByUser_UserId(user.getUserId())
                .stream()
                .map(this::toRegistrationResponse)
                .toList();
    }

    // =========================================================
    // 6. CANCEL A REGISTRATION
    // =========================================================

    @Transactional
    public RegistrationResponse cancelRegistration(
            Long registrationId,
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Registration registration =
                registrationRepository
                        .findByRegistrationIdAndUser_UserId(
                                registrationId,
                                user.getUserId())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Registration not found"));

        if (!"REGISTERED".equalsIgnoreCase(
                registration.getRegistrationStatus())) {

            throw new RuntimeException(
                    "This registration is already cancelled "
                            + "or is no longer active");
        }

        Event event = registration.getEvent();

        if ("CANCELLED".equalsIgnoreCase(
                event.getEventStatus())) {

            throw new RuntimeException(
                    "This event has already been cancelled");
        }

        LocalDate eventDate = event.getEventDate();
        LocalTime startTime = event.getStartTime();

        if (eventDate == null || startTime == null) {
            throw new RuntimeException(
                    "The event date and start time "
                            + "have not been configured");
        }

        LocalDateTime eventStart =
                LocalDateTime.of(eventDate, startTime);

        LocalDateTime cancellationDeadline =
                eventStart.minusHours(24);

        LocalDateTime now = LocalDateTime.now();

        if (!now.isBefore(cancellationDeadline)) {
            throw new RuntimeException(
                    "Cancellation is allowed only more than "
                            + "24 hours before the event starts");
        }

        registration.setRegistrationStatus("CANCELLED");

        Registration saved =
                registrationRepository.save(registration);

        try {
            emailService.sendEventCancellationEmail(
                    user.getEmail(),
                    user.getName(),
                    event.getEventName()
            );
        } catch (Exception ex) {
            logger.error(
                    "Registration {} was cancelled, but the "
                            + "cancellation email failed.",
                    saved.getRegistrationId(),
                    ex
            );
        }

        return toRegistrationResponse(saved);
    }

    // =========================================================
    // 7. CHECK EVENT SEAT AVAILABILITY
    // =========================================================

    @Transactional(readOnly = true)
    public EventAvailabilityResponse getEventAvailability(
            Long eventId) {

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new RuntimeException("Event not found"));

        LocalDateTime now = LocalDateTime.now();

        long registeredSeats =
                registrationRepository
                        .countByEvent_EventIdAndRegistrationStatus(
                                eventId,
                                "REGISTERED");

        LocalDateTime expiryTime =
                now.minusMinutes(PENDING_PAYMENT_MINUTES);

        long activePendingSeats =
                registrationRepository
                        .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                                eventId,
                                "PAYMENT_PENDING",
                                expiryTime);

        long availableSeats = Math.max(
                0L,
                (long) event.getCapacity()
                        - registeredSeats
                        - activePendingSeats
        );

        return new EventAvailabilityResponse(
                event.getEventId(),
                event.getEventName(),
                event.getCapacity(),
                registeredSeats,
                availableSeats
        );
    }

    // =========================================================
    // 8. ALL REGISTRATIONS (Admin View)
    // =========================================================

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getAllRegistrations() {
        return registrationRepository.findAll()
                .stream()
                .map(this::toRegistrationResponse)
                .toList();
    }

    // =========================================================
    // 9. CONVERT REGISTRATION TO RESPONSE
    // =========================================================

    @Transactional
    public RegistrationResponse checkIn(String rawTicketCode) {
        String ticketCode = extractTicketCode(rawTicketCode);
        if (ticketCode == null || ticketCode.isBlank()) throw new IllegalArgumentException("Enter a ticket code");
        Registration registration = registrationRepository.findByTicketCode(ticketCode)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found"));
        if ("REVOKED".equalsIgnoreCase(registration.getTicketStatus())) throw new IllegalArgumentException("This ticket has been revoked");
        if ("CANCELLED".equalsIgnoreCase(registration.getRegistrationStatus())) throw new IllegalArgumentException("This registration is cancelled");
        if (registration.getCheckedInAt() != null) throw new IllegalArgumentException("This ticket was already used at " + registration.getCheckedInAt());
        registration.setCheckedInAt(LocalDateTime.now());
        return toRegistrationResponse(registrationRepository.save(registration));
    }

    @Transactional
    public RegistrationResponse revokeTicket(Long registrationId) {
        Registration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalArgumentException("Registration not found"));
        registration.setTicketStatus("REVOKED");
        return toRegistrationResponse(registrationRepository.save(registration));
    }

    @Transactional
    public RegistrationResponse cancelByAdmin(Long registrationId) {
        Registration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalArgumentException("Registration not found"));
        if ("CANCELLED".equalsIgnoreCase(registration.getRegistrationStatus())) {
            throw new IllegalArgumentException("This registration is already cancelled");
        }
        registration.setRegistrationStatus("CANCELLED");
        registration.setTicketStatus("REVOKED");
        return toRegistrationResponse(registrationRepository.save(registration));
    }

    private RegistrationResponse toRegistrationResponse(
            Registration registration) {

        Event event = registration.getEvent();
        User user = registration.getUser();

        RegistrationResponse response = new RegistrationResponse(
                registration.getRegistrationId(),
                event.getEventId(),
                event.getEventName(),
                registration.getRegistrationDate(),
                registration.getRegistrationStatus()
        );

        response.setTicketCode(registration.getTicketCode());
        response.setTicketStatus(registration.getTicketStatus());
        response.setCheckedInAt(registration.getCheckedInAt());
        response.setIsGroupRegistration(Boolean.TRUE.equals(registration.getIsGroupRegistration()));
        response.setTeamName(registration.getTeamName());
        response.setTeamSize(registration.getTeamSize() != null ? registration.getTeamSize() : 1);
        response.setTeamMembers(registration.getTeamMembers());

        // Event and venue metadata
        response.setVenue(event.getVenue());
        response.setEventDate(event.getEventDate());
        response.setStartTime(event.getStartTime());
        response.setEndTime(event.getEndTime());
        response.setEventType(event.getEventType());
        response.setRegistrationFee(event.getRegistrationFee());

        if (event.getOrganizer() != null) {
            response.setOrganizerName(event.getOrganizer().getOrganizerName());
            response.setOrganizerPhone(event.getOrganizerPhone() != null && !event.getOrganizerPhone().isBlank()
                    ? event.getOrganizerPhone()
                    : event.getOrganizer().getMobile());
        }

        // Participant metadata
        if (user != null) {
            response.setParticipantName(user.getName());
            response.setParticipantEmail(user.getEmail());
            response.setParticipantMobile(user.getMobile());
            if (user.getCollege() != null) {
                response.setParticipantCollege(user.getCollege().getCollegeName());
            }
        }

        return response;
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> getTicketQr(Long registrationId, String email) {
        Registration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalArgumentException("Registration not found"));
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!reg.getUser().getUserId().equals(user.getUserId())) {
            throw new IllegalArgumentException("You can only access your own entry passes.");
        }
        if (!"REGISTERED".equalsIgnoreCase(reg.getRegistrationStatus())) {
            throw new IllegalArgumentException("Entry QR is available only for confirmed registrations.");
        }
        if ("REVOKED".equalsIgnoreCase(reg.getTicketStatus())) {
            throw new IllegalArgumentException("This ticket has been revoked.");
        }

        String code = reg.getTicketCode() != null && !reg.getTicketCode().isBlank()
                ? reg.getTicketCode()
                : "ES-" + reg.getRegistrationId();
        Event event = reg.getEvent();
        StringBuilder qrPayload = new StringBuilder();
        qrPayload.append("EventSphere Official Pass\n");
        qrPayload.append("Ticket: ").append(code).append('\n');
        qrPayload.append("Event: ").append(event.getEventName()).append('\n');
        qrPayload.append("Date: ").append(event.getEventDate() != null ? event.getEventDate().toString() : "TBA");
        if (event.getStartTime() != null) {
            qrPayload.append(" ").append(event.getStartTime().toString());
        }
        qrPayload.append('\n');
        qrPayload.append("Venue: ").append(event.getVenue() != null ? event.getVenue() : "Campus Venue").append('\n');
        qrPayload.append("Participant: ").append(user.getName()).append(" (").append(user.getEmail()).append(")\n");
        if (user.getCollege() != null && user.getCollege().getCollegeName() != null) {
            qrPayload.append("College: ").append(user.getCollege().getCollegeName()).append('\n');
        }
        if (Boolean.TRUE.equals(reg.getIsGroupRegistration()) && reg.getTeamName() != null) {
            qrPayload.append("Team: ").append(reg.getTeamName())
                    .append(" (").append(reg.getTeamSize() != null ? reg.getTeamSize() : 1).append(" members)\n");
        }
        qrPayload.append("Fee: ").append("FREE".equalsIgnoreCase(event.getEventType()) ? "Free" : "INR " + event.getRegistrationFee()).append('\n');
        qrPayload.append("Status: CONFIRMED");

        return java.util.Map.of(
                "registrationId", reg.getRegistrationId(),
                "ticketCode", code,
                "qrPayload", qrPayload.toString(),
                "qrCodeDataUrl", UpiQrService.toPngDataUrl(qrPayload.toString())
        );
    }

    private static String extractTicketCode(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        for (String line : trimmed.split("\\R")) {
            String l = line.trim();
            if (l.toLowerCase().startsWith("ticket:")) {
                return l.substring("ticket:".length()).trim();
            }
        }
        return trimmed;
    }

    @Transactional(readOnly = true)
    public void emailRegistrationReceipt(Long registrationId, String email) {
        Registration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalArgumentException("Registration not found"));
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!reg.getUser().getUserId().equals(user.getUserId())) {
            throw new IllegalArgumentException("You can only access your own registrations.");
        }

        Event event = reg.getEvent();
        String teamInfo = Boolean.TRUE.equals(reg.getIsGroupRegistration())
                ? "Team '" + reg.getTeamName() + "' (" + reg.getTeamSize() + " members)"
                : null;
        String fee = "FREE".equalsIgnoreCase(event.getEventType()) ? "Free" : "₹" + event.getRegistrationFee();

        emailService.sendOfficialReceiptEmail(
                user.getEmail(),
                user.getName(),
                event.getEventName(),
                reg.getTicketCode() != null ? reg.getTicketCode() : "ES-" + reg.getRegistrationId(),
                event.getEventDate() != null ? event.getEventDate().toString() : "TBD",
                event.getStartTime() != null ? event.getStartTime().toString() : null,
                event.getVenue() != null ? event.getVenue() : "Campus Venue",
                fee,
                teamInfo
        );
    }
}
