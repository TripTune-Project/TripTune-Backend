package com.triptune.travel.repository.dto;

public record PlaceRegionQueryDto(
        Long placeId,
        String country,
        String city,
        String district,
        String thumbnailS3ObjectKey
) {}
