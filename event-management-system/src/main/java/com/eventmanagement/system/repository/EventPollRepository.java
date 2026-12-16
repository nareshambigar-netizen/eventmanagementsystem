package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventPoll;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventPollRepository extends JpaRepository<EventPoll, Long> {
    List<EventPoll> findByEvent_EventIdOrderByCreatedAtDesc(Long eventId);
}
