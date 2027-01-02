package com.triptune.travel.repository;

import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.repository.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Set;

public interface TravelPlaceRepositoryCustom {
    Page<PlaceDistanceQueryDto> findAllByLocation(Pageable pageable, PlaceLocationRequest placeLocationRequest, int radius);
    Page<PlaceBasicDistanceQueryDto> findAllByJungGu(Pageable pageable);
    Page<PlaceDistanceQueryDto> searchAllByLocation(Pageable pageable, PlaceSearchRequest placeSearchRequest);
    Page<PlaceDistanceQueryDto> searchAllByJungGu(Pageable pageable, String keyword);
    Page<PlaceQueryDto> searchAllWithoutDistance(Pageable pageable, String keyword);
    Page<PlaceBasicQueryDto> findAllByJungGuWithoutDistance(Pageable pageable);
    List<PlaceRegionQueryDto> findAllByIdsWithLocationAndThumbnail(Set<Long> placeIds);
    List<PlaceCardQueryDto> findPopularTravelPlaces(CityType cityType);
}
