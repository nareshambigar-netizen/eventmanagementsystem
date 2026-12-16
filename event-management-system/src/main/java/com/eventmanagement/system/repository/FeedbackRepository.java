package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    List<Feedback> findByEvent_EventIdOrderByCreatedAtDesc(Long eventId);
    Optional<Feedback> findByUser_UserIdAndEvent_EventId(Long userId, Long eventId);
    List<Feedback> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    boolean existsByUser_UserIdAndEvent_EventId(Long userId, Long eventId);
}
