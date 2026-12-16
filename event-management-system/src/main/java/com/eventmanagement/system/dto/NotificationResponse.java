package com.eventmanagement.system.dto;

import java.time.LocalDateTime;

public class NotificationResponse {

    private Long notificationId;
    private Long eventId;
    private String eventName;
    private String notificationType;
    private String message;
    private String notificationStatus;
    private LocalDateTime createdAt;

    public NotificationResponse(
            Long notificationId,
            Long eventId,
            String eventName,
            String notificationType,
            String message,
            String notificationStatus,
            LocalDateTime createdAt) {

        this.notificationId = notificationId;
        this.eventId = eventId;
        this.eventName = eventName;
        this.notificationType = notificationType;
        this.message = message;
        this.notificationStatus = notificationStatus;
        this.createdAt = createdAt;
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public String getNotificationType() {
        return notificationType;
    }

    public String getMessage() {
        return message;
    }

    public String getNotificationStatus() {
        return notificationStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}