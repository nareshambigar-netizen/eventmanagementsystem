package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.NotificationResponse;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Notification;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.NotificationRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final EmailService emailService;
    private final NotificationPushPublisher notificationPushPublisher;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            EmailService emailService,
            NotificationPushPublisher notificationPushPublisher) {

        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.emailService = emailService;
        this.notificationPushPublisher = notificationPushPublisher;
    }

    /** Create a notification that may or may not be tied to an event (e.g. social or system alerts). */
    @Transactional
    public Notification createUserNotification(
            User user,
            Event event,
            String notificationType,
            String message) {
        if (user == null) {
            return null;
        }
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setEvent(event);
        notification.setNotificationType(notificationType);
        notification.setMessage(message);
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());

        Notification saved = notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(saved);
        return saved;
    }

    // Create a notification for a user
    @Transactional
    public Notification createNotification(
            Long userId,
            Long eventId,
            String notificationType,
            String message) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Event event = eventId != null
                ? eventRepository.findById(eventId)
                        .orElseThrow(() -> new RuntimeException("Event not found"))
                : null;

        return createUserNotification(user, event, notificationType, message);
    }

    // Get all notifications belonging to the logged-in user
    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        List<Notification> notifications =
                notificationRepository
                        .findByUser_UserIdOrderByCreatedAtDesc(
                                user.getUserId());

        return notifications.stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Count unread notifications
    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return notificationRepository
                .countByUser_UserIdAndNotificationStatus(
                        user.getUserId(), "UNREAD");
    }

    // Mark a notification as read
    @Transactional
    public NotificationResponse markAsRead(
            Long notificationId,
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Notification notification = notificationRepository
                .findByNotificationIdAndUser_UserId(
                        notificationId, user.getUserId())
                .orElseThrow(() ->
                        new RuntimeException("Notification not found"));

        notification.setNotificationStatus("READ");

        Notification savedNotification =
                notificationRepository.save(notification);

        return convertToResponse(savedNotification);
    }

    @Transactional
    public int markAllAsRead(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        List<Notification> notifications = notificationRepository
                .findByUser_UserIdOrderByCreatedAtDesc(user.getUserId());
        int updated = 0;
        for (Notification n : notifications) {
            if (!"READ".equalsIgnoreCase(n.getNotificationStatus())) {
                n.setNotificationStatus("READ");
                updated++;
            }
        }
        if (updated > 0) {
            notificationRepository.saveAll(notifications);
        }
        return updated;
    }

    // Convert the Notification entity into a safe DTO
    private NotificationResponse convertToResponse(
            Notification notification) {

        Event event = notification.getEvent();
        return new NotificationResponse(
                notification.getNotificationId(),
                event != null ? event.getEventId() : null,
                event != null ? event.getEventName() : null,
                notification.getNotificationType(),
                notification.getMessage(),
                notification.getNotificationStatus(),
                notification.getCreatedAt()
        );
    }
}
