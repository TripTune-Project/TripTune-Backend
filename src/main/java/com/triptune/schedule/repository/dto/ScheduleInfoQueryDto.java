package com.triptune.schedule.repository.dto;

import com.triptune.attendee.enums.AttendeeRole;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ScheduleInfoQueryDto(
        Long scheduleId,
        AttendeeRole attendeeRole,
        String scheduleName,
        LocalDate startDate,
        LocalDate endDate,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
){}
