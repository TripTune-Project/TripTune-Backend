package com.triptune.bookmark.repository.dto;

public record PlaceBookmarkQueryDto (
        Long placeId,
        String country,
        String city,
        String district,
        String address,
        String detailAddress,
        String placeName,
        String thumbnailS3ObjectKey
) {}
