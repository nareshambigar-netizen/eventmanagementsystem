package com.eventmanagement.system.dto;

import com.eventmanagement.system.entity.EmailDelivery;
import java.time.LocalDateTime;

public record EmailDeliveryResponse(
        Long id, String recipient, String subject, String status, int attempts,
        String lastError, LocalDateTime createdAt, LocalDateTime sentAt) {
    public static EmailDeliveryResponse from(EmailDelivery row) {
        return new EmailDeliveryResponse(row.getId(), row.getRecipient(), row.getSubject(),
                row.getStatus(), row.getAttempts(), row.getLastError(), row.getCreatedAt(), row.getSentAt());
    }
}
