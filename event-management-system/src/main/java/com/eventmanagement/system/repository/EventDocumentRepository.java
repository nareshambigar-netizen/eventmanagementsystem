package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventDocumentRepository extends JpaRepository<EventDocument, Long> {
    List<EventDocument> findByEvent_EventIdOrderByCreatedAtDesc(Long eventId);
}
