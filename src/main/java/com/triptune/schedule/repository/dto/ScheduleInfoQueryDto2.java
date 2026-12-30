package com.triptune.schedule.repository.dto;

import com.triptune.attendee.enums.AttendeeRole;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ScheduleInfoQueryDto2(
        Long scheduleId,
        AttendeeRole attendeeRole,
        String scheduleName,
        LocalDate startDate,
        LocalDate endDate,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
){}
