package com.triptune.travel.repository.dto;

public interface ThemePlaceRow {
    Long getPlaceId();
    String getAddress();
    String getDetailAddress();
    String getPlaceName();
    String getThumbnailS3ObjectKey();
}
