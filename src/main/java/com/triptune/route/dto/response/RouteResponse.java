package com.triptune.route.dto.response;

import com.triptune.route.repository.dto.RouteQueryDto;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RouteResponse {
    private Long routeId;
    private int routeOrder;
    private Long placeId;
    private String country;
    private String city;
    private String district;
    private String address;
    private String detailAddress;
    private double latitude;
    private double longitude;
    private String placeName;
    private String thumbnailUrl;

    @Builder
    public RouteResponse(Long routeId, int routeOrder, Long placeId, String country, String city, String district, String address, String detailAddress, double latitude, double longitude, String placeName, String thumbnailUrl) {
        this.routeId = routeId;
        this.routeOrder = routeOrder;
        this.placeId = placeId;
        this.country = country;
        this.city = city;
        this.district = district;
        this.address = address;
        this.detailAddress = detailAddress;
        this.latitude = latitude;
        this.longitude = longitude;
        this.placeName = placeName;
        this.thumbnailUrl = thumbnailUrl;
    }


    public static RouteResponse of(RouteQueryDto routeQueryDto, String thumbnailUrl){
        return RouteResponse.builder()
                .routeId(routeQueryDto.routeId())
                .routeOrder(routeQueryDto.routeOrder())
                .placeId(routeQueryDto.placeId())
                .country(routeQueryDto.country())
                .city(routeQueryDto.city())
                .district(routeQueryDto.district())
                .address(routeQueryDto.address())
                .detailAddress(routeQueryDto.detailAddress())
                .latitude(routeQueryDto.latitude())
                .longitude(routeQueryDto.longitude())
                .placeName(routeQueryDto.placeName())
                .thumbnailUrl(thumbnailUrl)
                .build();
    }
}
