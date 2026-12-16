package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventCategoryRepository extends JpaRepository<EventCategory, Long> {

}