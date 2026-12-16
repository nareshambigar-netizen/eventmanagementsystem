
package com.eventmanagement.system.dto;

import java.math.BigDecimal;

public class RazorpayOrderResponse {

    private Long paymentId;
    private Long registrationId;

    private String razorpayOrderId;
    private String razorpayKeyId;

    private Long amount;
    private String currency;

    private String eventName;
    private String participantName;
    private String participantEmail;
    private String participantMobile;

    public RazorpayOrderResponse() {
    }

    public RazorpayOrderResponse(
            Long paymentId,
            Long registrationId,
            String razorpayOrderId,
            String razorpayKeyId,
            Long amount,
            String currency,
            String eventName,
            String participantName,
            String participantEmail,
            String participantMobile) {

        this.paymentId = paymentId;
        this.registrationId = registrationId;
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayKeyId = razorpayKeyId;
        this.amount = amount;
        this.currency = currency;
        this.eventName = eventName;
        this.participantName = participantName;
        this.participantEmail = participantEmail;
        this.participantMobile = participantMobile;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public Long getRegistrationId() {
        return registrationId;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayKeyId() {
        return razorpayKeyId;
    }

    public Long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getEventName() {
        return eventName;
    }

    public String getParticipantName() {
        return participantName;
    }

    public String getParticipantEmail() {
        return participantEmail;
    }

    public String getParticipantMobile() {
        return participantMobile;
    }
}
