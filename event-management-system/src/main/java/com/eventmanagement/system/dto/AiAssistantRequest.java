package com.eventmanagement.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiAssistantRequest(
        @NotBlank @Size(max = 1500) String message) {
}
