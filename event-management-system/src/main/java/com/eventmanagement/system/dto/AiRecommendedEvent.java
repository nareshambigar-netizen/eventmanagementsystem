package com.eventmanagement.system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AiRecommendedEvent(
        Long eventId,
        String eventName,
        String categoryName,
        LocalDate eventDate,
        String venue,
        String eventType,
        BigDecimal registrationFee,
        String eventImage) {
}
