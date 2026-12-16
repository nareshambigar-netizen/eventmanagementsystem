package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.UserFollow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {
    boolean existsByFollower_UserIdAndFollowing_UserId(Long followerId, Long followingId);
    boolean existsByFollower_UserIdAndFollowing_UserIdAndStatus(Long followerId, Long followingId, String status);
    Optional<UserFollow> findByFollower_UserIdAndFollowing_UserId(Long followerId, Long followingId);
    long countByFollowing_UserId(Long followingId);
    long countByFollowing_UserIdAndStatus(Long followingId, String status);
    long countByFollower_UserId(Long followerId);
    long countByFollower_UserIdAndStatus(Long followerId, String status);
    List<UserFollow> findByFollowing_UserIdOrderByCreatedAtDesc(Long followingId);
    List<UserFollow> findByFollowing_UserIdAndStatusOrderByCreatedAtDesc(Long followingId, String status);
    List<UserFollow> findByFollower_UserIdOrderByCreatedAtDesc(Long followerId);
    List<UserFollow> findByFollower_UserIdAndStatusOrderByCreatedAtDesc(Long followerId, String status);
}
