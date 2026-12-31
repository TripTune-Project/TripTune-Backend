package com.triptune.travel.repository;

import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.repository.dto.PlaceDistanceQueryDto;
import com.triptune.travel.repository.dto.PlaceQueryDto;
import com.triptune.travel.repository.dto.PlaceSimpleQueryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TravelPlaceRepositoryCustom {
    Page<PlaceDistanceQueryDto> findAllByLocation(Pageable pageable, PlaceLocationRequest placeLocationRequest, int radius);
    Page<PlaceDistanceQueryDto> findAllByJungGu(Pageable pageable);
    Page<PlaceDistanceQueryDto> searchByLocation(Pageable pageable, PlaceSearchRequest placeSearchRequest);
    Page<PlaceDistanceQueryDto> searchByJungGu(Pageable pageable, String keyword);
    Page<PlaceQueryDto> searchAll(Pageable pageable, String keyword);
    Page<PlaceQueryDto> findAllByJungGuWithoutDistance(Pageable pageable);
    List<PlaceSimpleQueryDto> findPopular(CityType cityType);
}
