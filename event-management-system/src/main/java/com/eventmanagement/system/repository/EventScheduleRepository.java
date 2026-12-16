package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventScheduleRepository extends JpaRepository<EventSchedule, Long> {

}