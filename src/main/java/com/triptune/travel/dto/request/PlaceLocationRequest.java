package com.triptune.travel.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@NoArgsConstructor
public class PlaceLocationRequest {

    private Double latitude;    // 위도
    private Double longitude;   // 경도


    @Builder
    public PlaceLocationRequest(Double latitude, Double longitude){
        this.latitude = latitude;
        this.longitude = longitude;
    }
}
