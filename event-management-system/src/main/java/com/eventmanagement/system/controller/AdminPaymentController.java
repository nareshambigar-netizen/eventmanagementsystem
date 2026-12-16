package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.PaymentResponse;
import com.eventmanagement.system.service.PaymentService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/payments")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(
            PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // 0. View all payments
    @GetMapping
    public List<PaymentResponse> getAllPayments(
            Authentication authentication) {

        return paymentService.getAllPayments(
                authentication.getName());
    }

    // 1. View refund requests and refund history
    @GetMapping("/refunds")
    public List<PaymentResponse> getAllRefundRequests(
            Authentication authentication) {

        return paymentService.getAllRefundRequests(
                authentication.getName());
    }

    // 2. Start processing a requested refund
    @PostMapping("/{paymentId}/refund/process")
    public PaymentResponse processRefund(
            @PathVariable Long paymentId,
            Authentication authentication) {

        return paymentService.processRefund(
                paymentId,
                authentication.getName());
    }

    // 3. Record a refund after verifying the actual transfer
    @PostMapping("/{paymentId}/refund/complete")
    public PaymentResponse completeRefund(
            @PathVariable Long paymentId,
            @RequestBody CompleteRefundRequest request,
            Authentication authentication) {

        return paymentService.completeRefund(
                paymentId,
                request.getRefundTransactionId(),
                authentication.getName());
    }

    // 4. Reject a pending refund request
    @PostMapping("/{paymentId}/refund/reject")
    public PaymentResponse rejectRefund(
            @PathVariable Long paymentId,
            @RequestBody RejectRefundRequest request,
            Authentication authentication) {

        return paymentService.rejectRefund(
                paymentId,
                request.getReason(),
                authentication.getName());
    }

    // Request DTO for refund completion
    public static class CompleteRefundRequest {

        private String refundTransactionId;

        public String getRefundTransactionId() {
            return refundTransactionId;
        }

        public void setRefundTransactionId(
                String refundTransactionId) {
            this.refundTransactionId = refundTransactionId;
        }
    }

    // Request DTO for refund rejection
    public static class RejectRefundRequest {

        private String reason;

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
}