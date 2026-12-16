package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Get all notifications for a particular user
    List<Notification> findByUser_UserIdOrderByCreatedAtDesc(Long userId);

    // Get a particular notification belonging to a user
    Optional<Notification> findByNotificationIdAndUser_UserId(
            Long notificationId,
            Long userId
    );

    // Count unread notifications for a user
    long countByUser_UserIdAndNotificationStatus(
            Long userId,
            String notificationStatus
    );

    List<Notification> findTop200ByOrderByCreatedAtDesc();
}