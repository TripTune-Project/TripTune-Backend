package com.triptune.travel.service;

import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.util.PageUtils;
import com.triptune.travel.dto.response.*;
import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.enums.ThemeType;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.travel.repository.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TravelPlaceService {
    private static final int RADIUS_SIZE = 5;

    private final TravelPlaceRepository travelPlaceRepository;
    private final BookmarkRepository bookmarkRepository;
    private final S3ObjectManager s3ObjectManager;


    public Page<PlaceDistanceResponse> getTravelPlacesWithLocation(int page, Long memberId, PlaceLocationRequest locationRequest) {
        Pageable pageable = PageUtils.defaultPageable(page);
        Page<PlaceDistanceQueryDto> placePage = travelPlaceRepository.findAllByLocation(pageable, locationRequest, RADIUS_SIZE);
        Page<PlaceDistanceResponse> responsePage = toPlaceDistanceResponse(placePage);

        Set<Long> placeIds = extractPlaceIdsFromDistance(responsePage.getContent());
        markBookmarkedPlaces(responsePage, placeIds, memberId);

        return responsePage;
    }


    public Page<PlaceDistanceResponse> getTravelPlacesWithoutLocation(int page, Long memberId) {
        Pageable pageable = PageUtils.defaultPageable(page);
        Page<PlaceBasicDistanceQueryDto> placePage = travelPlaceRepository.findAllByJungGu(pageable);

        Set<Long> placeIds = extractPlaceIdsFromBasicDistance(placePage.getContent());

        Map<Long, PlaceRegionQueryDto> placeRegionMap = findPlaceRegionMap(placeIds);
        Page<PlaceDistanceResponse> responsePage = toPlaceDistanceResponse(placePage, placeRegionMap);

        markBookmarkedPlaces(responsePage, placeIds, memberId);

        return responsePage;

    }

    public Page<PlaceDistanceResponse> searchTravelPlacesWithLocation(int page, Long memberId, PlaceSearchRequest searchRequest) {
        Pageable pageable = PageUtils.defaultPageable(page);
        Page<PlaceDistanceQueryDto> placePage = travelPlaceRepository.searchAllByLocation(pageable, searchRequest);
        Page<PlaceDistanceResponse> responsePage = toPlaceDistanceResponse(placePage);

        Set<Long> placeIds = extractPlaceIdsFromDistance(responsePage.getContent());
        markBookmarkedPlaces(responsePage, placeIds, memberId);

        return responsePage;
    }


    public Page<PlaceDistanceResponse> searchTravelPlacesWithoutLocation(int page, Long memberId, PlaceSearchRequest searchRequest) {
        Pageable pageable = PageUtils.defaultPageable(page);
        Page<PlaceDistanceQueryDto> placePage = travelPlaceRepository.searchAllByJungGu(pageable, searchRequest.getKeyword());
        Page<PlaceDistanceResponse> responsePage = toPlaceDistanceResponse(placePage);

        Set<Long> placeIds = extractPlaceIdsFromDistance(responsePage.getContent());
        markBookmarkedPlaces(responsePage, placeIds, memberId);

        return responsePage;
    }


    public PlaceDetailResponse getTravelPlaceDetails(Long placeId, Long memberId) {
        TravelPlace travelPlace = getTravelPlaceDetailById(placeId);

        boolean isBookmark = isBookmarked(memberId, placeId);

        List<TravelImageResponse> travelImageResponses = travelPlace.getTravelImages().stream()
                .map(image -> {
                    String imageUrl = s3ObjectManager.generateS3ObjectUrl(image.getS3ObjectKey());
                    return TravelImageResponse.of(image, imageUrl);
                }).toList();

        return PlaceDetailResponse.of(travelPlace, travelImageResponses, isBookmark);
    }


    public Page<PlaceResponse> getTravelPlacesByJungGu(int page) {
        Pageable pageable = PageUtils.travelPageable(page);
        Page<PlaceBasicQueryDto> placePage = travelPlaceRepository.findAllByJungGuWithoutDistance(pageable);
        Set<Long> placeIds = extractPlaceIdsFromBasic(placePage.getContent());

        Map<Long, PlaceRegionQueryDto> placeRegionMap = findPlaceRegionMap(placeIds);

        return placePage.map(place -> {
            PlaceRegionQueryDto placeRegion = placeRegionMap.get(place.placeId());

            String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(placeRegion.thumbnailS3ObjectKey());
            return PlaceResponse.of(place, placeRegion, thumbnailUrl);
        });

    }


    public Page<PlaceResponse> searchTravelPlaces(int page, String keyword) {
        Pageable pageable = PageUtils.travelPageable(page);
        Page<PlaceQueryDto> placePage = travelPlaceRepository.searchAllWithoutDistance(pageable, keyword);
        return toPlaceResponse(placePage);
    }


    public List<PlaceCardResponse> getPopularTravelPlacesByCity(CityType cityType) {
        List<PlaceCardQueryDto> places = travelPlaceRepository.findPopularTravelPlaces(cityType);
        return toPlaceCardResponse(places);
    }


    public List<PlaceCardResponse> getRecommendTravelPlacesByTheme(ThemeType themeType) {
        List<ThemePlaceRow> rows = themeType.getApiContentTypeCodes().stream()
                .flatMap(code -> travelPlaceRepository.findRecommendTravelPlacesByTheme(code).stream())
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(rows);

        return rows.stream()
                .limit(20)
                .map(place -> {
                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(place.getThumbnailS3ObjectKey());
                    return PlaceCardResponse.of(place, thumbnailUrl);
                }).toList();

    }


    private TravelPlace getTravelPlaceDetailById(Long placeId) {
        return travelPlaceRepository.findDetailById(placeId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.DATA_NOT_FOUND));
    }

    private boolean isBookmarked(Long memberId, Long placeId) {
        return memberId != null && bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(memberId, placeId);
    }


    private Set<Long> extractPlaceIdsFromDistance(List<PlaceDistanceResponse> placeResponses){
        return placeResponses.stream()
                .map(PlaceDistanceResponse::getPlaceId)
                .collect(Collectors.toSet());
    }

    private Set<Long> extractPlaceIdsFromBasic(List<PlaceBasicQueryDto> placeQueryDtos) {
        return placeQueryDtos.stream()
                .map(PlaceBasicQueryDto::placeId)
                .collect(Collectors.toSet());
    }


    private Set<Long> extractPlaceIdsFromBasicDistance(List<PlaceBasicDistanceQueryDto> placeQueryDtos) {
        return placeQueryDtos.stream()
                .map(PlaceBasicDistanceQueryDto::placeId)
                .collect(Collectors.toSet());
    }



    private Page<PlaceDistanceResponse> toPlaceDistanceResponse(Page<PlaceDistanceQueryDto> placePage){
        return placePage.map(place -> {
            String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(place.getThumbnailS3ObjectKey());
            return PlaceDistanceResponse.of(place, thumbnailUrl);
        });
    }


    private void markBookmarkedPlaces(Page<PlaceDistanceResponse> placeResponses, Set<Long> placeIds, Long memberId){
        if(memberId == null) {
            return;
        }

        Set<Long> bookmarkedPlaceIds = bookmarkRepository.findBookmarkedPlaceIds(memberId, placeIds);

        placeResponses.stream()
                .filter(response -> bookmarkedPlaceIds.contains(response.getPlaceId()))
                .forEach(PlaceDistanceResponse::updateBookmarkStatusTrue);
    }



    private Map<Long, PlaceRegionQueryDto> findPlaceRegionMap(Set<Long> placeIds) {
        if (placeIds.isEmpty()){
            return Collections.emptyMap();
        }

        List<PlaceRegionQueryDto> placeDetails = travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds);

        return placeDetails.stream()
                .collect(Collectors.toMap(PlaceRegionQueryDto::placeId, Function.identity()));
    }


    private Page<PlaceResponse> toPlaceResponse(Page<PlaceQueryDto> placePage){
        return placePage.map(place -> {
                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(place.getThumbnailS3ObjectKey());
                    return PlaceResponse.of(place, thumbnailUrl);
                });
    }


    private Page<PlaceDistanceResponse> toPlaceDistanceResponse(Page<PlaceBasicDistanceQueryDto> placePage,
                                                                Map<Long, PlaceRegionQueryDto> placeRegionMap){

        return placePage.map(place -> {
            PlaceRegionQueryDto placeRegion = placeRegionMap.get(place.placeId());

            String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(placeRegion.thumbnailS3ObjectKey());
            return PlaceDistanceResponse.of(place, placeRegion, thumbnailUrl);
        });
    }


    private List<PlaceCardResponse> toPlaceCardResponse(List<PlaceCardQueryDto> places) {
        return places.stream()
                .map(place -> {
                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(place.getThumbnailS3ObjectKey());
                    return PlaceCardResponse.of(place, thumbnailUrl);
                }).toList();
    }



}
