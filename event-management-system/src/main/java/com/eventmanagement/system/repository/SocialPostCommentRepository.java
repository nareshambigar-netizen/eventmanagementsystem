package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.SocialPostComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SocialPostCommentRepository extends JpaRepository<SocialPostComment, Long> {
    List<SocialPostComment> findByPost_IdOrderByCreatedAtAsc(Long postId);
    long countByPost_Id(Long postId);
    void deleteByPost_Id(Long postId);
}
