package com.eventmanagement.system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponse {

    private Long paymentId;
    private Long registrationId;
    private Long eventId;
    private String eventName;
    private BigDecimal amount;
    private String paymentMethod;
    private String paymentStatus;
    private String transactionId;
    private String razorpayOrderId;
    private LocalDateTime paymentDate;
    private LocalDateTime createdAt;

    // Refund details
    private String refundStatus;
    private BigDecimal refundAmount;
    private LocalDateTime refundDate;
    private String refundTransactionId;
    private LocalDateTime refundRequestedAt;
    private String refundReason;

    public PaymentResponse(
            Long paymentId,
            Long registrationId,
            Long eventId,
            String eventName,
            BigDecimal amount,
            String paymentMethod,
            String paymentStatus,
            String transactionId,
            LocalDateTime paymentDate,
            LocalDateTime createdAt) {

        this.paymentId = paymentId;
        this.registrationId = registrationId;
        this.eventId = eventId;
        this.eventName = eventName;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.transactionId = transactionId;
        this.paymentDate = paymentDate;
        this.createdAt = createdAt;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public Long getRegistrationId() {
        return registrationId;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getRefundStatus() {
        return refundStatus;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public LocalDateTime getRefundDate() {
        return refundDate;
    }

    public String getRefundTransactionId() {
        return refundTransactionId;
    }

    public LocalDateTime getRefundRequestedAt() {
        return refundRequestedAt;
    }

    public String getRefundReason() {
        return refundReason;
    }

    public void setRefundStatus(String refundStatus) {
        this.refundStatus = refundStatus;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        this.refundAmount = refundAmount;
    }

    public void setRefundDate(LocalDateTime refundDate) {
        this.refundDate = refundDate;
    }

    public void setRefundTransactionId(String refundTransactionId) {
        this.refundTransactionId = refundTransactionId;
    }

    public void setRefundRequestedAt(LocalDateTime refundRequestedAt) {
        this.refundRequestedAt = refundRequestedAt;
    }

    public void setRefundReason(String refundReason) {
        this.refundReason = refundReason;
    }

    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }
}