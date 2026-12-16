package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.CompetitionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CompetitionResultRepository extends JpaRepository<CompetitionResult, Long> {
    List<CompetitionResult> findByEvent_EventIdOrderByRankPositionAscIdAsc(Long eventId);
}
