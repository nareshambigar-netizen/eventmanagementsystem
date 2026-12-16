package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EmailDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

public interface EmailDeliveryRepository extends JpaRepository<EmailDelivery, Long> {
    List<EmailDelivery> findTop25ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            List<String> statuses, LocalDateTime due);
    List<EmailDelivery> findTop100ByOrderByCreatedAtDesc();

    @Modifying
    @Transactional
    @Query("update EmailDelivery e set e.status = 'PROCESSING', e.updatedAt = :now where e.id = :id and e.status in ('QUEUED','RETRY')")
    int claim(Long id, LocalDateTime now);

    @Modifying
    @Transactional
    @Query("update EmailDelivery e set e.status = 'RETRY', e.nextAttemptAt = :now where e.status = 'PROCESSING' and e.updatedAt < :staleBefore")
    int recoverStale(LocalDateTime staleBefore, LocalDateTime now);
}
