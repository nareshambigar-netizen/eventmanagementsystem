package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.Organizer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OrganizerRepository extends JpaRepository<Organizer, Long> {
    Optional<Organizer> findByUser_UserId(Long userId);
    Optional<Organizer> findByEmailIgnoreCase(String email);
}
