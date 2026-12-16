package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.NotificationResponse;
import com.eventmanagement.system.service.NotificationService;
import com.eventmanagement.system.service.FirebasePushService;
import com.eventmanagement.system.dto.DeviceTokenRequest;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

import org.springframework.security.core.Authentication;

@RestController
@RequestMapping({"/api/notifications", "/api/participant/notifications", "/api/organizer/notifications"})
public class NotificationController {

    private final NotificationService notificationService;
    private final FirebasePushService firebasePushService;

    public NotificationController(
            NotificationService notificationService,
            FirebasePushService firebasePushService) {
        this.notificationService = notificationService;
        this.firebasePushService = firebasePushService;
    }

    @GetMapping("/push/status")
    public java.util.Map<String, Boolean> pushStatus() {
        return java.util.Map.of("configured", firebasePushService.isConfigured());
    }

    @PostMapping("/push/device")
    public org.springframework.http.ResponseEntity<Void> registerPushDevice(
            @Valid @RequestBody DeviceTokenRequest request, Authentication authentication) {
        firebasePushService.registerDevice(authentication.getName(), request.token());
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    @DeleteMapping("/push/device")
    public org.springframework.http.ResponseEntity<Void> unregisterPushDevice(
            @Valid @RequestBody DeviceTokenRequest request, Authentication authentication) {
        firebasePushService.unregisterDevice(authentication.getName(), request.token());
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    // Get all notifications for the logged-in participant
    @GetMapping
    public List<NotificationResponse> getMyNotifications(
            Authentication authentication) {

        return notificationService.getMyNotifications(
                authentication.getName());
    }

    // Get unread notification count
    @GetMapping("/unread-count")
    public long getUnreadCount(Authentication authentication) {

        return notificationService.getUnreadCount(
                authentication.getName());
    }

    // Mark a notification as read
    @PutMapping("/{notificationId}/read")
    public NotificationResponse markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication) {

        return notificationService.markAsRead(
                notificationId,
                authentication.getName());
    }

    @PutMapping("/read-all")
    public java.util.Map<String, Integer> markAllAsRead(Authentication authentication) {
        int updated = notificationService.markAllAsRead(authentication.getName());
        return java.util.Map.of("updated", updated);
    }
}
