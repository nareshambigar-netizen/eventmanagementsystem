package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SocialConversationRepository extends JpaRepository<SocialConversation, Long> {
    @Query("SELECT c FROM SocialConversation c JOIN SocialConversationMember m ON m.conversation = c WHERE m.user.userId = :userId ORDER BY c.lastMessageAt DESC")
    List<SocialConversation> findAllForUserOrderByLastMessageAtDesc(@Param("userId") Long userId);

    @Query("SELECT c FROM SocialConversation c WHERE c.groupConversation = false AND EXISTS (SELECT m1 FROM SocialConversationMember m1 WHERE m1.conversation = c AND m1.user.userId = :userA) AND EXISTS (SELECT m2 FROM SocialConversationMember m2 WHERE m2.conversation = c AND m2.user.userId = :userB)")
    Optional<SocialConversation> findDirectBetween(@Param("userA") Long userA, @Param("userB") Long userB);

    Optional<SocialConversation> findFirstByEvent_EventIdAndGroupConversationTrue(Long eventId);
}
