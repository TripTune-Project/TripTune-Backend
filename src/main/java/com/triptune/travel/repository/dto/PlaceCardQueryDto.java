package com.triptune.travel.repository.dto;

public record PlaceCardQueryDto(
        Long placeId,
        String address,
        String detailAddress,
        String placeName,
        String thumbnailS3ObjectKey
) {
}