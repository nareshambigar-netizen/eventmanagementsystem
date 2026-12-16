package com.eventmanagement.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MobileOtpRequest(
        @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$") String mobile,
        String code) {}
