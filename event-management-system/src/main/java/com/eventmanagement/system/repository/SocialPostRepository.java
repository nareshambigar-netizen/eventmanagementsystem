package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialPostRepository extends JpaRepository<SocialPost, Long> {
    Page<SocialPost> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<SocialPost> findByEvent_EventIdOrderByCreatedAtDesc(Long eventId, Pageable pageable);
    Page<SocialPost> findByAuthor_UserIdOrderByCreatedAtDesc(Long authorId, Pageable pageable);
}
