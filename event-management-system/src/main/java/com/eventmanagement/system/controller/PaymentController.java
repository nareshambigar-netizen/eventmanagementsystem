package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.PaymentResponse;
import com.eventmanagement.system.dto.RazorpayOrderResponse;
import com.eventmanagement.system.dto.RazorpayPaymentVerificationRequest;
import com.eventmanagement.system.dto.UpiQrResponse;
import com.eventmanagement.system.service.PaymentService;
import com.eventmanagement.system.service.UpiQrService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/participant/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final UpiQrService upiQrService;

    public PaymentController(PaymentService paymentService, UpiQrService upiQrService) {
        this.paymentService = paymentService;
        this.upiQrService = upiQrService;
    }

    @GetMapping("/registrations/{registrationId}/upi-qr")
    public UpiQrResponse getUpiQr(@PathVariable Long registrationId, Authentication authentication) {
        return upiQrService.createForPendingRegistration(registrationId, authentication.getName());
    }

    // 1. Initiate a payment
    @PostMapping("/initiate")
    public RazorpayOrderResponse initiatePayment(
            @RequestBody PaymentRequest request,
            Authentication authentication) {

        return paymentService.initiatePayment(
                request.getRegistrationId(),
                authentication.getName());
    }

    @PostMapping("/verify")
    public PaymentResponse verifyPayment(
            @RequestBody RazorpayPaymentVerificationRequest request,
            Authentication authentication) {
        return paymentService.verifyPayment(request, authentication.getName());
    }

    @PostMapping("/registrations/{registrationId}/reconcile")
    public PaymentResponse reconcilePayment(
            @PathVariable Long registrationId,
            Authentication authentication) {
        return paymentService.reconcilePendingRegistration(registrationId, authentication.getName());
    }

    // 2. Get the logged-in participant's payments
    @GetMapping("/my")
    public List<PaymentResponse> getMyPayments(
            Authentication authentication) {

        return paymentService.getMyPayments(
                authentication.getName());
    }

    // Create a notification for an existing payment
    @PostMapping("/{paymentId}/create-notification")
    public Map<String, String> createNotificationForExistingPayment(
            @PathVariable Long paymentId,
            Authentication authentication) {

        String message =
                paymentService.createNotificationForExistingPayment(
                        paymentId,
                        authentication.getName());

        return Map.of("message", message);
    }

    // Request a refund
    @PostMapping("/{paymentId}/refund-request")
    public PaymentResponse requestRefund(
            @PathVariable Long paymentId,
            @RequestBody RefundRequest request,
            Authentication authentication) {

        return paymentService.requestRefund(
                paymentId,
                request.getReason(),
                authentication.getName());
    }

    // Check the refund status of your own payment
    @GetMapping("/{paymentId}/refund-status")
    public PaymentResponse getMyRefundStatus(
            @PathVariable Long paymentId,
            Authentication authentication) {

        return paymentService.getMyRefundStatus(
                paymentId,
                authentication.getName());
    }

    // Payment request DTO
    public static class PaymentRequest {

        private Long registrationId;

        public Long getRegistrationId() {
            return registrationId;
        }

        public void setRegistrationId(Long registrationId) {
            this.registrationId = registrationId;
        }

    }

    // Refund request DTO
    public static class RefundRequest {

        private String reason;

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
}
