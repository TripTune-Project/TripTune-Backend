package com.triptune.travel.dto.response;

import com.triptune.travel.repository.dto.PlaceSimpleQueryDto;
import com.triptune.travel.repository.dto.ThemePlaceRow;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.access.method.P;

@Getter
@NoArgsConstructor
public class PlaceSimpleResponse {
    private Long placeId;
    private String address;
    private String detailAddress;
    private String placeName;
    private String thumbnailUrl;

    @Builder
    public PlaceSimpleResponse(Long placeId, String address, String detailAddress, String placeName, String thumbnailUrl) {
        this.placeId = placeId;
        this.address = address;
        this.detailAddress = detailAddress;
        this.placeName = placeName;
        this.thumbnailUrl = thumbnailUrl;
    }

    public static PlaceSimpleResponse of(PlaceSimpleQueryDto simpleQueryDto, String thumbnailUrl){
        return PlaceSimpleResponse.builder()
                .placeId(simpleQueryDto.getPlaceId())
                .address(simpleQueryDto.getAddress())
                .detailAddress(simpleQueryDto.getDetailAddress())
                .placeName(simpleQueryDto.getPlaceName())
                .thumbnailUrl(thumbnailUrl)
                .build();
    }

    public static PlaceSimpleResponse of(ThemePlaceRow row, String thumbnailUrl){
        return PlaceSimpleResponse.builder()
                .placeId(row.getPlaceId())
                .address(row.getAddress())
                .detailAddress(row.getDetailAddress())
                .placeName(row.getPlaceName())
                .thumbnailUrl(thumbnailUrl)
                .build();
    }

}
