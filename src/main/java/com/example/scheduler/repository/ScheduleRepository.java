package com.example.scheduler.repository;

import com.example.scheduler.model.Schedule;
import com.example.scheduler.model.ScheduleVisibility;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
    List<Schedule> findByOwnerId(Long ownerId);
    List<Schedule> findByOwnerIdAndVisibility(Long ownerId, ScheduleVisibility visibility);
    java.util.Optional<Schedule> findByIdAndOwnerId(Long id, Long ownerId);
}
