package com.triptune.travel.dto.response;

import com.triptune.travel.repository.dto.PlaceCardQueryDto;
import com.triptune.travel.repository.dto.ThemePlaceRow;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PlaceCardResponse {
    private Long placeId;
    private String address;
    private String detailAddress;
    private String placeName;
    private String thumbnailUrl;

    @Builder
    public PlaceCardResponse(Long placeId, String address, String detailAddress, String placeName, String thumbnailUrl) {
        this.placeId = placeId;
        this.address = address;
        this.detailAddress = detailAddress;
        this.placeName = placeName;
        this.thumbnailUrl = thumbnailUrl;
    }

    public static PlaceCardResponse of(PlaceCardQueryDto simpleQueryDto, String thumbnailUrl){
        return PlaceCardResponse.builder()
                .placeId(simpleQueryDto.getPlaceId())
                .address(simpleQueryDto.getAddress())
                .detailAddress(simpleQueryDto.getDetailAddress())
                .placeName(simpleQueryDto.getPlaceName())
                .thumbnailUrl(thumbnailUrl)
                .build();
    }

    public static PlaceCardResponse of(ThemePlaceRow row, String thumbnailUrl){
        return PlaceCardResponse.builder()
                .placeId(row.getPlaceId())
                .address(row.getAddress())
                .detailAddress(row.getDetailAddress())
                .placeName(row.getPlaceName())
                .thumbnailUrl(thumbnailUrl)
                .build();
    }

}
