package com.triptune.travel.repository.dto;

public record PlaceBasicQueryDto(
    Long placeId,
    String address,
    String detailAddress,
    Double latitude,
    Double longitude,
    String placeName
){}
