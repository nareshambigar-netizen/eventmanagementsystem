
package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.Registration;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RegistrationRepository
        extends JpaRepository<Registration, Long> {

    boolean existsByUser_UserIdAndEvent_EventId(
            Long userId,
            Long eventId
    );

    long countByEvent_EventIdAndRegistrationStatus(
            Long eventId,
            String registrationStatus
    );

    // Count pending registrations that are still within their expiry window
    long countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
            Long eventId,
            String registrationStatus,
            LocalDateTime expiryTime
    );

    List<Registration> findByUser_UserId(Long userId);

    Optional<Registration> findByRegistrationIdAndUser_UserId(
            Long registrationId,
            Long userId
    );

    Optional<Registration> findByUser_UserIdAndEvent_EventId(
            Long userId,
            Long eventId
    );

    boolean existsByUser_UserId(Long userId);

    Optional<Registration> findByTicketCode(String ticketCode);

    List<Registration> findByEvent_EventId(Long eventId);

    List<Registration> findByEvent_EventIdAndRegistrationStatus(
            Long eventId,
            String registrationStatus
    );
}
