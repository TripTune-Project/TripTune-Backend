package com.triptune.attendee.repository.dto;

public record AuthorQueryDto(
        Long scheduleId,
        String nickname,
        String profileS3ObjectKey
) {}
