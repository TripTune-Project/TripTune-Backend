package com.triptune.route.repository.dto;

public record ThumbnailQueryDto(
        Long scheduleId,
        String s3ObjectKey
) {}
