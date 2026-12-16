package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.CompetitionRound;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CompetitionRoundRepository extends JpaRepository<CompetitionRound, Long> {
    List<CompetitionRound> findByEvent_EventIdOrderByRoundNumberAscIdAsc(Long eventId);
}
