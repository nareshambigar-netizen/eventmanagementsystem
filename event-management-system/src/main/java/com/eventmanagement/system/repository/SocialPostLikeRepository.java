package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialPostLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SocialPostLikeRepository extends JpaRepository<SocialPostLike, Long> {
    Optional<SocialPostLike> findByPost_IdAndUser_UserId(Long postId, Long userId);
    boolean existsByPost_IdAndUser_UserId(Long postId, Long userId);
    long countByPost_Id(Long postId);
    void deleteByPost_Id(Long postId);
}
