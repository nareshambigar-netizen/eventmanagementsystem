package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventCollabPost;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventCollabPostRepository extends JpaRepository<EventCollabPost, Long> {
    List<EventCollabPost> findByEvent_EventIdOrderByPinnedDescCreatedAtDesc(Long eventId);
}
