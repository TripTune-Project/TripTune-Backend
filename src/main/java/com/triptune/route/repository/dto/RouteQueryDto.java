package com.triptune.route.repository.dto;

public record RouteQueryDto (
    Long routeId,
    int routeOrder,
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
){}
