package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.College;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CollegeRepository extends JpaRepository<College, Long> {
    List<College> findByStateIgnoreCaseOrderByCollegeTypeAscCollegeNameAsc(String state);
    boolean existsByCollegeNameIgnoreCaseAndCityIgnoreCaseAndStateIgnoreCase(String collegeName, String city, String state);
    Optional<College> findFirstByCollegeNameIgnoreCase(String collegeName);
}
