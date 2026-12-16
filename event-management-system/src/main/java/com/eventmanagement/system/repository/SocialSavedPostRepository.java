package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialSavedPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SocialSavedPostRepository extends JpaRepository<SocialSavedPost, Long> {
    Optional<SocialSavedPost> findByPost_IdAndUser_UserId(Long postId, Long userId);
    boolean existsByPost_IdAndUser_UserId(Long postId, Long userId);
    Page<SocialSavedPost> findByUser_UserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    void deleteByPost_Id(Long postId);
}
