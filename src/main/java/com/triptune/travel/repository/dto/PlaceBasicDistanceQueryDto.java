package com.triptune.travel.repository.dto;

public record PlaceBasicDistanceQueryDto(
    Long placeId,
    String address,
    String detailAddress,
    Double latitude,
    Double longitude,
    String placeName,
    Double distance
){}
