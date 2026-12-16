package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialConversationMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SocialConversationMemberRepository extends JpaRepository<SocialConversationMember, Long> {
    boolean existsByConversation_IdAndUser_UserId(Long conversationId, Long userId);
    List<SocialConversationMember> findByConversation_Id(Long conversationId);
}
