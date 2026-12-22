package com.example.scheduler.model.dto;

import com.example.scheduler.model.Schedule;
import com.example.scheduler.model.ScheduleVisibility;
import java.time.LocalDateTime;
import java.time.ZoneId;

public record ScheduleSummary(
        Long id,
        String title,
        String description,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        ScheduleVisibility visibility,
        boolean hidden
) {
    public static ScheduleSummary from(Schedule schedule) {
        ZoneId zone = ZoneId.systemDefault();
        return new ScheduleSummary(
                schedule.getId(),
                schedule.getTitle(),
                schedule.getDescription(),
                LocalDateTime.ofInstant(schedule.getStartsAt(), zone),
                LocalDateTime.ofInstant(schedule.getEndsAt(), zone),
                schedule.getVisibility(),
                schedule.getVisibility() == ScheduleVisibility.HIDDEN);
    }
}
