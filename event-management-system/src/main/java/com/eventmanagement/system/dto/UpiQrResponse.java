package com.eventmanagement.system.dto;

import java.math.BigDecimal;

public record UpiQrResponse(
        Long registrationId,
        String eventName,
        String eventImage,
        String upiId,
        BigDecimal amount,
        String currency,
        String upiUri,
        String qrCodeDataUrl,
        String paymentStatus,
        String verificationMessage) {
}
