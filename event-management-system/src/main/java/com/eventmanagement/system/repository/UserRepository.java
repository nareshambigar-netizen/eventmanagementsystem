package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    boolean existsByMobile(String mobile);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<User> findByEmail(String email);
    java.util.List<User> findByRoleOrderByCreatedAtAsc(String role);

    boolean existsByCollege_CollegeId(Long collegeId);

    long countByRoleAndAdminScopeIgnoreCase(String role, String adminScope);
}
