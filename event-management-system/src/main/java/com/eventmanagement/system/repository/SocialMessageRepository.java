package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SocialMessageRepository extends JpaRepository<SocialMessage, Long> {
    Page<SocialMessage> findByConversation_IdOrderByCreatedAtDesc(Long conversationId, Pageable pageable);
    Optional<SocialMessage> findTopByConversation_IdOrderByCreatedAtDesc(Long conversationId);
}
