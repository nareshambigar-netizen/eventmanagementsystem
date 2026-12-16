package com.eventmanagement.system.service;

public final class UpiIdValidator {
    private static final String VPA_PATTERN = "(?i)^[a-z0-9][a-z0-9._-]{0,254}@[a-z0-9][a-z0-9.-]{0,61}[a-z0-9]$";

    private UpiIdValidator() { }

    public static String normalizeForEventType(String eventType, String upiId) {
        if ("FREE".equalsIgnoreCase(eventType)) return null;
        String normalized = upiId == null ? "" : upiId.trim();
        if (!"PAID".equalsIgnoreCase(eventType) || !normalized.matches(VPA_PATTERN)) {
            throw new IllegalArgumentException("Enter a valid UPI ID for paid events (example: events@upi)");
        }
        return normalized;
    }

    public static boolean isValid(String upiId) {
        return upiId != null && upiId.trim().matches(VPA_PATTERN);
    }
}
