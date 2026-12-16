package com.eventmanagement.system.dto;

import java.util.List;

public record AiAssistantResponse(
        String answer,
        List<AiRecommendedEvent> recommendedEvents) {
}
