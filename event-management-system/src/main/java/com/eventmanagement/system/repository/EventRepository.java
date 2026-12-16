package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.eventId = :eventId")
    java.util.Optional<Event> findByIdForUpdate(@Param("eventId") Long eventId);

    boolean existsByCategory_CategoryId(Long categoryId);

    boolean existsByOrganizer_OrganizerId(Long organizerId);

    // Search events by name
    List<Event> findByEventNameContainingIgnoreCase(String eventName);
    List<Event> findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCaseOrderByEventDateAsc(String approvalStatus, String eventStatus);
    Page<Event> findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCase(String approvalStatus, String eventStatus, Pageable pageable);
    Page<Event> findByEventNameContainingIgnoreCaseAndApprovalStatusIgnoreCaseAndEventStatusIgnoreCase(
            String eventName, String approvalStatus, String eventStatus, Pageable pageable);
    List<Event> findByCreatedBy_UserIdOrderByCreatedAtDesc(Long userId);
    List<Event> findByApprovalStatusIgnoreCaseAndApprovalCollege_CollegeIdAndApprovalDepartmentIgnoreCaseOrderByCreatedAtAsc(String status, Long collegeId, String department);
    List<Event> findByApprovalStatusIgnoreCaseAndApprovalCollege_CollegeIdAndApprovalDepartmentIgnoreCaseAndCreatedBy_UserIdNotOrderByCreatedAtAsc(String status, Long collegeId, String department, Long creatorId);

    // Filter events by category ID
    List<Event> findByCategory_CategoryId(Long categoryId);

    // Filter events by event type: FREE or PAID
    List<Event> findByEventTypeIgnoreCase(String eventType);

    // Filter events by category ID and event type together
    List<Event> findByCategory_CategoryIdAndEventTypeIgnoreCase(
            Long categoryId, String eventType);
}
