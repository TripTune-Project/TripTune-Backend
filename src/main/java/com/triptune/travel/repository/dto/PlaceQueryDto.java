package com.triptune.travel.repository.dto;

public record PlaceQueryDto(
        Long placeId,
        String country,
        String city,
        String district,
        String address,
        String detailAddress,
        Double latitude,
        Double longitude,
        String placeName,
        String thumbnailS3ObjectKey
) { }