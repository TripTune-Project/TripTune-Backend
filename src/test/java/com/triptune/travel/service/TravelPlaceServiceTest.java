package com.triptune.travel.service;

import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.common.entity.*;
import com.triptune.common.fixture.*;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.util.PageUtils;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.travel.dto.response.*;
import com.triptune.travel.fixture.TravelImageFixture;
import com.triptune.travel.fixture.TravelPlaceFixture;
import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.entity.TravelImage;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.travel.repository.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.*;

import static com.triptune.travel.enums.ThemeType.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TravelPlaceServiceTest {
    @InjectMocks private TravelPlaceService travelPlaceService;
    @Mock private TravelPlaceRepository travelPlaceRepository;
    @Mock private BookmarkRepository bookmarkRepository;
    @Mock private S3ObjectManager s3ObjectManager;

    private Country country;
    private City seoul;
    private District gangnam;

    private ContentType attractionContentType;
    private ContentType sportsContentType;
    private ContentType lodgingContentType;

    private Member member;

    @BeforeEach
    void setUp(){
        country = CountryFixture.createCountry();
        seoul = CityFixture.createSeoul(country);
        gangnam = DistrictFixture.createDistrict(seoul, "강남구");
        attractionContentType = ContentTypeFixture.createContentType(ATTRACTIONS);
        sportsContentType = ContentTypeFixture.createContentType(SPORTS);
        lodgingContentType = ContentTypeFixture.createContentType(LODGING);

        ProfileImage profileImage = ProfileImageFixture.createProfileImage("memberImage");
        member = MemberFixture.createNativeTypeMember("member", profileImage);
    }


    @Test
    @DisplayName("회원의 위치를 기반으로 여행지 목록 조회")
    void getTravelPlacesWithLocation_member(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithId(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndLocation(
                2L,
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                12.333,
                160.3333
        );

        PlaceLocationRequest request = TravelPlaceFixture.createTravelLocationRequest(37.4970465429, 127.0281573537);

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(places, pageable, places.size());

        Set<Long> placeIds = new HashSet<>(List.of(placeWithThumb.getPlaceId()));

        when(travelPlaceRepository.findAllByLocation(pageable, request, 5))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);
        when(bookmarkRepository.findBookmarkedPlaceIds(eq(1L), any()))
                .thenReturn(placeIds);


        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithLocation(1, 1L, request);


        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus)
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, true),
                        tuple(placeWithoutThumb.getPlaceName(), null, false)
                );

        assertThat(content.get(0).getDistance()).isNotNull();
        assertThat(content.get(1).getDistance()).isNotNull();
    }

    @Test
    @DisplayName("회원의 위치를 기반으로 여행지 목록을 조회할 때 데이터가 없는 경우")
    void getTravelPlacesWithLocation_member_emptyResult(){
        // given
        PlaceLocationRequest request = TravelPlaceFixture.createTravelLocationRequest(0.0, 0.0);

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.findAllByLocation(pageable, request, 5))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithLocation(1, member.getMemberId(), request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("비회원의 위치를 기반으로 여행지 목록 조회")
    void getTravelPlacesWithLocation_nonMember(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithLocation(
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                12.333,
                160.3333
        );

        PlaceLocationRequest request = TravelPlaceFixture.createTravelLocationRequest(37.4970465429, 127.0281573537);

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(places, pageable, places.size());

        when(travelPlaceRepository.findAllByLocation(pageable, request, 5))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithLocation(1, null, request);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus)
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, false),
                        tuple(placeWithoutThumb.getPlaceName(), null, false)
                );

        assertThat(content.get(0).getDistance()).isNotNull();
        assertThat(content.get(1).getDistance()).isNotNull();
    }



    @Test
    @DisplayName("비회원의 위치를 기반으로 여행지 목록을 조회할 때 데이터가 없는 경우")
    void getTravelPlacesWithLocation_nonMember_emptyResult(){
        // given
        PlaceLocationRequest request = TravelPlaceFixture.createTravelLocationRequest(0.0, 0.0);

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.findAllByLocation(pageable, request, 5))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithLocation(1, null, request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
    }


    @Test
    @DisplayName("회원의 위치 없이 여행지 목록 조회")
    void getTravelPlacesWithoutLocation_member(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1",
                0
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                2L,
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                0.1
        );

        List<PlaceBasicDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceBasicDistanceQueryDto(placeWithThumb),
                TravelPlaceFixture.createPlaceBasicDistanceQueryDto(placeWithoutThumb)
        );
        Page<PlaceBasicDistanceQueryDto> placePages = PageUtils.createPage(places, PageUtils.defaultPageable(1), places.size());

        Set<Long> placeIds = new HashSet<>(List.of(placeWithThumb.getPlaceId(), placeWithoutThumb.getPlaceId()));
        List<PlaceRegionQueryDto> regions = List.of(
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithoutThumb, null)
        );

        Set<Long> bookmarkedPlaceIds = new HashSet<>(List.of(placeWithThumb.getPlaceId()));

        when(travelPlaceRepository.findAllByJungGu(any(Pageable.class)))
                .thenReturn(placePages);
        when(travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds))
                .thenReturn(regions);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);
        when(bookmarkRepository.findBookmarkedPlaceIds(eq(1L), any()))
                .thenReturn(bookmarkedPlaceIds);


        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithoutLocation(1, 1L);


        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus,
                        PlaceDistanceResponse::getDistance)
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, true, 0.0),
                        tuple(placeWithoutThumb.getPlaceName(), null, false, 0.1)
                );
    }

    @Test
    @DisplayName("회원의 위치 없이 여행지 목록을 조회할 때 데이터가 없는 경우")
    void getTravelPlacesWithoutLocation_member_emptyResult(){
        // given
        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceBasicDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.findAllByJungGu(pageable))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithoutLocation(1, member.getMemberId());

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("비회원의 위치 없이 여행지 목록 조회")
    void getTravelPlacesWithoutLocation_nonMember(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1",
                0
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                2L,
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                0.1
        );

        List<PlaceBasicDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceBasicDistanceQueryDto(placeWithThumb),
                TravelPlaceFixture.createPlaceBasicDistanceQueryDto(placeWithoutThumb)
        );
        Page<PlaceBasicDistanceQueryDto> placePage = PageUtils.createPage(places, PageUtils.defaultPageable(1), places.size());

        Set<Long> placeIds = new HashSet<>(List.of(placeWithThumb.getPlaceId(), placeWithoutThumb.getPlaceId()));
        List<PlaceRegionQueryDto> regions = List.of(
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithoutThumb, null)
        );

        when(travelPlaceRepository.findAllByJungGu(any(Pageable.class)))
                .thenReturn(placePage);
        when(travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds))
                .thenReturn(regions);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithoutLocation(1, null);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus,
                        PlaceDistanceResponse::getDistance)
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, false, 0.0),
                        tuple(placeWithoutThumb.getPlaceName(), null, false, 0.1)
                );
    }



    @Test
    @DisplayName("비회원의 위치 없이 여행지 목록을 조회할 때 데이터가 없는 경우")
    void getTravelPlacesWithoutLocation_nonMember_emptyResult(){
        // given
        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceBasicDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.findAllByJungGu(pageable))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.getTravelPlacesWithoutLocation(1, null);

        // then
        verify(travelPlaceRepository, never()).findAllByIdsWithLocationAndThumbnail(any());
        assertThat(response.getTotalElements()).isEqualTo(0);
    }



    @Test
    @DisplayName("회원의 위치를 기반으로 여행지 검색")
    void searchTravelPlacesWithLocation_member(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithId(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndLocation(
                2L,
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                12.333,
                160.3333
        );

        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.49, 127.0, "여행지");

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(places, pageable, places.size());
        Set<Long> placeIds = new HashSet<>(List.of(placeWithThumb.getPlaceId()));

        when(travelPlaceRepository.searchAllByLocation(pageable, request))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);
        when(bookmarkRepository.findBookmarkedPlaceIds(eq(1L), any()))
                .thenReturn(placeIds);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithLocation(1, 1L, request);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus
                )
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, true),
                        tuple(placeWithoutThumb.getPlaceName(), null, false)
                );

        assertThat(content.get(0).getDistance()).isNotNull();
        assertThat(content.get(1).getDistance()).isNotNull();
    }

    @Test
    @DisplayName("회원의 위치를 기반으로 여행지 검색할 때 검색 결과가 존재하지 않는 경우")
    void searchTravelPlacesWithLocation_member_emptyResult(){
        // given
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.49, 127.0, "ㅁㄴㅇㄹ");

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.searchAllByLocation(pageable, request))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithLocation(1, member.getMemberId(), request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);

    }

    @Test
    @DisplayName("비회원의 위치를 기반으로 여행지를 검색할 때, 검색 결과가 존재하는 경우")
    void searchTravelPlacesWithLocation_nonMember(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithLocation(
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                12.333,
                160.3333
        );

        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.49, 127.0, "여행지");

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> locations = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDto(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(locations, pageable, locations.size());

        when(travelPlaceRepository.searchAllByLocation(pageable, request))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithLocation(1, null, request);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus
                ).containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, false),
                        tuple(placeWithoutThumb.getPlaceName(), null, false)
                );

        assertThat(content.get(0).getDistance()).isNotNull();
        assertThat(content.get(1).getDistance()).isNotNull();
    }


    @Test
    @DisplayName("비회원의 위치를 기반으로 여행지를 검색할 때 검색 결과가 존재하지 않는 경우")
    void searchTravelPlacesWithLocation_nonMember_emptyResult(){
        // given
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.49, 127.0, "ㅁㄴㅇㄹ");

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.searchAllByLocation(pageable, request))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithLocation(1, null, request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);

    }


    @Test
    @DisplayName("회원의 위치 없이 여행지 검색")
    void searchTravelPlacesWithoutLocation_member(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1",
                0
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                2L,
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                0.1
        );

        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest("여행지");

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDtoByJunggu(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDtoByJunggu(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(places, pageable, places.size());
        Set<Long> placeIds = new HashSet<>(List.of(placeWithThumb.getPlaceId()));

        when(travelPlaceRepository.searchAllByJungGu(pageable, request.getKeyword()))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);
        when(bookmarkRepository.findBookmarkedPlaceIds(eq(1L), any()))
                .thenReturn(placeIds);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithoutLocation(1, 1L, request);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus,
                        PlaceDistanceResponse::getDistance
                )
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, true, 0.0),
                        tuple(placeWithoutThumb.getPlaceName(), null, false, 0.1)
                );
    }

    @Test
    @DisplayName("회원의 위치 없이 검색할 때 검색 결과가 존재하지 않는 경우")
    void searchTravelPlacesWithoutLocation_member_emptyResult(){
        // given
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest("ㅁㄴㅇㄹ");

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.searchAllByJungGu(pageable, request.getKeyword()))
                .thenReturn(mockResponse);


        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithoutLocation(1, member.getMemberId(), request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);

    }

    @Test
    @DisplayName("비회원의 위치 없이 여행지 검색")
    void searchTravelPlacesWithoutLocation_nonMember(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1",
                0
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                country,
                seoul,
                gangnam,
                sportsContentType,
                "여행지2",
                0.1
        );

        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest("여행지");

        Pageable pageable = PageUtils.defaultPageable(1);
        List<PlaceDistanceQueryDto> locations = List.of(
                TravelPlaceFixture.createPlaceDistanceQueryDtoByJunggu(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceDistanceQueryDtoByJunggu(placeWithoutThumb, null)
        );
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(locations, pageable, locations.size());

        when(travelPlaceRepository.searchAllByJungGu(pageable, request.getKeyword()))
                .thenReturn(mockResponse);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(null))
                .thenReturn(null);


        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithoutLocation(1, null, request);

        // then
        List<PlaceDistanceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceResponse::getPlaceName,
                        PlaceDistanceResponse::getThumbnailUrl,
                        PlaceDistanceResponse::isBookmarkStatus,
                        PlaceDistanceResponse::getDistance
                )
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl, false, 0.0),
                        tuple(placeWithoutThumb.getPlaceName(), null, false, 0.1)
                );

    }

    @Test
    @DisplayName("비회원의 위치 없이 여행지 검색할 때 검색 결과가 존재하지 않는 경우")
    void searchTravelPlacesWithoutLocation_nonMember_emptyResult(){
        // given
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest("ㅁㄴㅇㄹ");

        Pageable pageable = PageUtils.defaultPageable(1);
        Page<PlaceDistanceQueryDto> mockResponse = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(travelPlaceRepository.searchAllByJungGu(pageable, request.getKeyword()))
                .thenReturn(mockResponse);

        // when
        Page<PlaceDistanceResponse> response = travelPlaceService.searchTravelPlacesWithoutLocation(1, null, request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("회원의 숙박을 제외한 여행지 상세 조회")
    void getTravelDetails_memberAndExceptLodging(){
        // given
        TravelPlace attractionPlace = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImageFixture.createTravelImage(attractionPlace, "test1", true);
        TravelImageFixture.createTravelImage(attractionPlace, "test2", false);

        when(travelPlaceRepository.findDetailById(1L))
                .thenReturn(Optional.of(attractionPlace));
        when(bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(1L, 1L))
                .thenReturn(true);

        // when
        PlaceDetailResponse response = travelPlaceService.getTravelPlaceDetails(1L, 1L);

        // then
        assertThat(response.getPlaceName()).isEqualTo(attractionPlace.getPlaceName());
        assertThat(response.getPlaceType()).isEqualTo(attractionPlace.getContentType().getContentTypeName());
        assertThat(response.getCheckInTime()).isNull();
        assertThat(response.getCheckOutTime()).isNull();
        assertThat(response.isBookmarkStatus()).isTrue();
        assertThat(response.getImageList()).hasSize(2);
    }

    @Test
    @DisplayName("비회원의 숙박을 제외한 여행지 상세 조회")
    void getTravelDetails_nonMemberAndExceptLodging(){
        // given
        TravelPlace attractionPlace = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImageFixture.createTravelImage(attractionPlace, "test1", true);
        TravelImageFixture.createTravelImage(attractionPlace, "test2", false);

        when(travelPlaceRepository.findDetailById(1L))
                .thenReturn(Optional.of(attractionPlace));

        // when
        PlaceDetailResponse response = travelPlaceService.getTravelPlaceDetails(1L, null);

        // then
        assertThat(response.getPlaceName()).isEqualTo(attractionPlace.getPlaceName());
        assertThat(response.getPlaceType()).isEqualTo(attractionPlace.getContentType().getContentTypeName());
        assertThat(response.getCheckInTime()).isNull();
        assertThat(response.getCheckOutTime()).isNull();
        assertThat(response.isBookmarkStatus()).isFalse();
        assertThat(response.getImageList()).hasSize(2);
    }

    @Test
    @DisplayName("회원의 숙박 여행지 상세 조회")
    void getTravelDetails_memberAndLodging(){
        // given
        TravelPlace lodgingPlace = TravelPlaceFixture.createLodgingTravelPlace(
                country,
                seoul,
                gangnam,
                lodgingContentType,
                "여행지2"
        );
        TravelImageFixture.createTravelImage(lodgingPlace, "test1", true);

        when(travelPlaceRepository.findDetailById(1L))
                .thenReturn(Optional.of(lodgingPlace));
        when(bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(1L, 1L))
                .thenReturn(true);


        // when
        PlaceDetailResponse response = travelPlaceService.getTravelPlaceDetails(1L, 1L);

        // then
        assertThat(response.getPlaceName()).isEqualTo(lodgingPlace.getPlaceName());
        assertThat(response.getDescription()).isEqualTo(lodgingPlace.getDescription());
        assertThat(response.getPlaceType()).isEqualTo(lodgingPlace.getContentType().getContentTypeName());
        assertThat(response.getUseTime()).isNull();
        assertThat(response.getCheckInTime()).isEqualTo(lodgingPlace.getCheckInTime());
        assertThat(response.getCheckOutTime()).isEqualTo(lodgingPlace.getCheckOutTime());
        assertThat(response.isBookmarkStatus()).isTrue();
        assertThat(response.getImageList()).hasSize(1);

    }

    @Test
    @DisplayName("비회원의 숙박 여행지 상세 조회")
    void getTravelDetails_nonMemberAndLodging(){
        // given
        TravelPlace lodgingPlace = TravelPlaceFixture.createLodgingTravelPlace(
                country,
                seoul,
                gangnam,
                lodgingContentType,
                "여행지2"
        );
        TravelImageFixture.createTravelImage(lodgingPlace, "test1", true);

        when(travelPlaceRepository.findDetailById(anyLong()))
                .thenReturn(Optional.of(lodgingPlace));


        // when
        PlaceDetailResponse response = travelPlaceService.getTravelPlaceDetails(2L, member.getMemberId());

        // then
        assertThat(response.getPlaceName()).isEqualTo(lodgingPlace.getPlaceName());
        assertThat(response.getDescription()).isEqualTo(lodgingPlace.getDescription());
        assertThat(response.getPlaceType()).isEqualTo(lodgingPlace.getContentType().getContentTypeName());
        assertThat(response.getUseTime()).isNull();
        assertThat(response.getCheckInTime()).isEqualTo(lodgingPlace.getCheckInTime());
        assertThat(response.getCheckOutTime()).isEqualTo(lodgingPlace.getCheckOutTime());
        assertThat(response.isBookmarkStatus()).isFalse();
        assertThat(response.getImageList()).hasSize(1);

    }

    @Test
    @DisplayName("여행지 상세 조회 시 데이터가 존재하지 않아 예외 발생")
    void getTravelDetails_placeNotFound(){
        // given
        when(travelPlaceRepository.findDetailById(1000L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelPlaceService.getTravelPlaceDetails(1000L, member.getMemberId()));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.DATA_NOT_FOUND);
    }



    @Test
    @DisplayName("중구 기준 여행지 조회")
    void getTravelPlacesByJungGu(){
        // given
        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                1L,
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1",
                0
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createTravelPlaceWithIdAndJungGuDistance(
                2L,
                country,
                seoul,
                gangnam,
                lodgingContentType,
                "여행지2",
                0.1
        );

        List<PlaceBasicQueryDto> places = List.of(
                TravelPlaceFixture.createPlaceBasicQueryDto(placeWithThumb),
                TravelPlaceFixture.createPlaceBasicQueryDto(placeWithoutThumb)
        );
        Page<PlaceBasicQueryDto> mockResponse = PageUtils.createPage(places, PageUtils.travelPageable(1), places.size());

        Set<Long> placeIds = Set.of(placeWithThumb.getPlaceId(), placeWithoutThumb.getPlaceId());
        List<PlaceRegionQueryDto> regions = List.of(
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceRegionQueryDto(placeWithoutThumb, null)
        );

        when(travelPlaceRepository.findAllByJungGuWithoutDistance(any()))
                .thenReturn(mockResponse);
        when(travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds))
                .thenReturn(regions);
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);

        // when
        Page<PlaceResponse> response = travelPlaceService.getTravelPlacesByJungGu(1);

        // then
        List<PlaceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceResponse::getPlaceName,
                        PlaceResponse::getThumbnailUrl
                )
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl),
                        tuple(placeWithoutThumb.getPlaceName(), null)
                );
    }

    @Test
    @DisplayName("중구 기준 여행지 조회 시 여행지 데이터 없는 경우")
    void getTravelPlacesByJungGu_emptyResult(){
        // given
        Pageable pageable = PageUtils.travelPageable(1);

        when(travelPlaceRepository.findAllByJungGuWithoutDistance(any()))
                .thenReturn(PageUtils.createPage(Collections.emptyList(), pageable, 0));

        // when
        Page<PlaceResponse> response = travelPlaceService.getTravelPlacesByJungGu(1);

        // then
        verify(travelPlaceRepository, never()).findAllByIdsWithLocationAndThumbnail(any());
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("여행지 검색")
    void searchTravelPlaces(){
        // given
        String keyword = "여행";

        TravelPlace placeWithThumb = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage placeThumb = TravelImageFixture.createTravelImage(placeWithThumb, "test1", true);
        TravelImageFixture.createTravelImage(placeWithThumb, "test2", false);
        String placeThumbUrl = S3Fixture.createS3ObjectUrl(placeThumb.getS3ObjectKey());

        TravelPlace placeWithoutThumb = TravelPlaceFixture.createLodgingTravelPlace(
                country,
                seoul,
                gangnam,
                lodgingContentType,
                "여행지2"
        );

        Pageable pageable = PageUtils.travelPageable(1);
        List<PlaceQueryDto> mockResponse = List.of(
                TravelPlaceFixture.createPlaceQueryDto(placeWithThumb, placeThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceQueryDto(placeWithoutThumb, null)
        );

        when(travelPlaceRepository.searchAllWithoutDistance(pageable, keyword))
                .thenReturn(PageUtils.createPage(mockResponse, pageable, mockResponse.size()));
        when(s3ObjectManager.generateS3ObjectUrl(placeThumb.getS3ObjectKey()))
                .thenReturn(placeThumbUrl);

        // when
        Page<PlaceResponse> response = travelPlaceService.searchTravelPlaces(1, keyword);

        // then
        List<PlaceResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(PlaceResponse::getPlaceName, PlaceResponse::getThumbnailUrl)
                .containsExactly(
                        tuple(placeWithThumb.getPlaceName(), placeThumbUrl),
                        tuple(placeWithoutThumb.getPlaceName(), null)
                );

    }

    @Test
    @DisplayName("여행지 검색 시 검색 결과 존재하지 않는 경우")
    void searchTravelPlaces_emptyResult(){
        // given
        String keyword = "ㅁㄴㅇㄹ";
        Pageable pageable = PageUtils.travelPageable(1);

        when(travelPlaceRepository.searchAllWithoutDistance(pageable, keyword))
                .thenReturn(PageUtils.createPage(Collections.emptyList(), pageable, 0));

        // when
        Page<PlaceResponse> response = travelPlaceService.searchTravelPlaces(1, keyword);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("인기 여행지 조회 - 전체")
    void findPopularTravelPlacesByCity_ALL(){
        // given
        TravelPlace gangnamPlace1 = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage gangnam1Thumb = TravelImageFixture.createTravelImage(gangnamPlace1, "test1", true);
        TravelImageFixture.createTravelImage(gangnamPlace1, "test2", false);
        String gangnam1ThumbUrl = S3Fixture.createS3ObjectUrl(gangnam1Thumb.getS3ObjectKey());

        TravelPlace gangnamPlace2 = TravelPlaceFixture.createLodgingTravelPlace(
                country,
                seoul,
                gangnam,
                lodgingContentType,
                "여행지2"
        );

        City busan = CityFixture.createBusan(country);
        District busanDistrict = DistrictFixture.createDistrict(busan, "금정구");
        TravelPlace busanPlace = TravelPlaceFixture.createTravelPlace(
                country,
                busan,
                busanDistrict,
                attractionContentType,
                "금정 여행지"
        );
        TravelImage busanThumb = TravelImageFixture.createTravelImage(busanPlace, "부산이미지1", true);
        String busanThumbUrl = S3Fixture.createS3ObjectUrl(busanThumb.getS3ObjectKey());

        City jeolla = CityFixture.createCity(country, "전라남도");
        District jeollaDistrict = DistrictFixture.createDistrict(busan, "보성구");
        TravelPlace jeollaPlace = TravelPlaceFixture.createTravelPlace(
                country,
                jeolla,
                jeollaDistrict,
                attractionContentType,
                "보성 여행지"
        );

        List<PlaceCardQueryDto> mockResult = List.of(
                TravelPlaceFixture.createPlaceCardQueryDto(jeollaPlace, null),
                TravelPlaceFixture.createPlaceCardQueryDto(busanPlace, busanThumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceCardQueryDto(gangnamPlace1, gangnam1Thumb.getS3ObjectKey()),
                TravelPlaceFixture.createPlaceCardQueryDto(gangnamPlace2, null)
        );

        when(travelPlaceRepository.findPopularTravelPlaces(CityType.ALL))
                .thenReturn(mockResult);
        when(s3ObjectManager.generateS3ObjectUrl(busanThumb.getS3ObjectKey()))
                .thenReturn(busanThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(gangnam1Thumb.getS3ObjectKey()))
                .thenReturn(gangnam1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(null))
                .thenReturn(null);

        // when
        List<PlaceCardResponse> response = travelPlaceService.getPopularTravelPlacesByCity(CityType.ALL);

        // then
        assertThat(response)
                .hasSize(4)
                .extracting(
                        PlaceCardResponse::getPlaceName,
                        PlaceCardResponse::getThumbnailUrl
                )
                .containsExactly(
                        tuple(jeollaPlace.getPlaceName(), null),
                        tuple(busanPlace.getPlaceName(), busanThumbUrl),
                        tuple(gangnamPlace1.getPlaceName(), gangnam1ThumbUrl),
                        tuple(gangnamPlace2.getPlaceName(), null)
                );
    }

    @Test
    @DisplayName("인기 여행지 조회 - 전라도")
    void findPopularTravelPlacesByCity_JEOLLA(){
        // given
        City jeolla1 = CityFixture.createCity(country, "전북특별자치도");
        District jeolla1District = DistrictFixture.createDistrict(jeolla1, "고창군");
        TravelPlace jeollaPlace1 = TravelPlaceFixture.createTravelPlace(
                country,
                jeolla1,
                jeolla1District,
                attractionContentType,
                "고창 여행지"
        );
        TravelImage jeolla1Thumb = TravelImageFixture.createTravelImage(jeollaPlace1, "부산이미지1", true);
        String jeolla1ThumbUrl = S3Fixture.createS3ObjectUrl(jeolla1Thumb.getS3ObjectKey());

        City jeolla2 = CityFixture.createCity(country, "전라남도");
        District jeolla2District = DistrictFixture.createDistrict(jeolla2, "보성구");
        TravelPlace jeollaPlace2 = TravelPlaceFixture.createTravelPlace(
                country,
                jeolla2,
                jeolla2District,
                attractionContentType,
                "보성 여행지"
        );

        List<PlaceCardQueryDto> mockResult = List.of(
                TravelPlaceFixture.createPlaceCardQueryDto(jeollaPlace2, null),
                TravelPlaceFixture.createPlaceCardQueryDto(jeollaPlace1, jeolla1Thumb.getS3ObjectKey())
        );

        when(travelPlaceRepository.findPopularTravelPlaces(CityType.JEOLLA))
                .thenReturn(mockResult);
        when(s3ObjectManager.generateS3ObjectUrl(jeolla1Thumb.getS3ObjectKey()))
                .thenReturn(jeolla1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(null))
                .thenReturn(null);

        // when
        List<PlaceCardResponse> response = travelPlaceService.getPopularTravelPlacesByCity(CityType.JEOLLA);

        // then
        assertThat(response)
                .hasSize(2)
                .extracting(
                        PlaceCardResponse::getPlaceName,
                        PlaceCardResponse::getThumbnailUrl
                )
                .containsExactly(
                        tuple(jeollaPlace2.getPlaceName(), null),
                        tuple(jeollaPlace1.getPlaceName(), jeolla1ThumbUrl)
                );
    }


    @Test
    @DisplayName("인기 여행지 조회 시 데이터 없는 경우")
    void findPopularTravelPlacesByCity_empty(){
        // given
        when(travelPlaceRepository.findPopularTravelPlaces(CityType.JEOLLA))
                .thenReturn(Collections.emptyList());

        // when
        List<PlaceCardResponse> response = travelPlaceService.getPopularTravelPlacesByCity(CityType.JEOLLA);

        // then
        assertThat(response.size()).isEqualTo(0);
        assertThat(response).isEmpty();

    }


    @Test
    @DisplayName("추천 테마 여행지 조회 - 전체")
    void findRecommendTravelPlacesByTheme_ALL(){
        // given
        TravelPlace attractionPlace1 = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage attraction1Thumb = TravelImageFixture.createTravelImage(attractionPlace1, "test1", true);
        TravelImageFixture.createTravelImage(attractionPlace1, "test2", false);
        String attraction1ThumbUrl = S3Fixture.createS3ObjectUrl(attraction1Thumb.getS3ObjectKey());

        City busan = CityFixture.createBusan(country);
        District busanDistrict = DistrictFixture.createDistrict(busan, "금정구");
        TravelPlace sportsPlace = TravelPlaceFixture.createTravelPlace(
                country,
                busan,
                busanDistrict,
                sportsContentType,
                "부산 여행지"
        );
        TravelImage sportsThumb = TravelImageFixture.createTravelImage(sportsPlace, "부산이미지1", true);
        String sportsThumbUrl = S3Fixture.createS3ObjectUrl(sportsThumb.getS3ObjectKey());

        City jeolla = CityFixture.createCity(country, "전라남도");
        District jeollaDistrict = DistrictFixture.createDistrict(busan, "보성구");
        TravelPlace attraction2 = TravelPlaceFixture.createTravelPlace(
                country,
                jeolla,
                jeollaDistrict,
                attractionContentType,
                "전라도 여행지"
        );
        TravelImage attraction2Thumb = TravelImageFixture.createTravelImage(attraction2, "부산이미지1", true);
        String attraction2ThumbUrl = S3Fixture.createS3ObjectUrl(attraction2Thumb.getS3ObjectKey());

        List<ThemePlaceRow> mockResult = new ArrayList<>(List.of(
                TravelPlaceFixture.createThemePlaceRow(attractionPlace1, attraction1Thumb.getS3ObjectKey()),
                TravelPlaceFixture.createThemePlaceRow(attraction2, attraction2Thumb.getS3ObjectKey()),
                TravelPlaceFixture.createThemePlaceRow(sportsPlace, sportsThumb.getS3ObjectKey())
        ));

        when(travelPlaceRepository.findRecommendTravelPlacesByTheme(anyInt()))
                .thenReturn(mockResult, List.of());
        when(s3ObjectManager.generateS3ObjectUrl(attraction1Thumb.getS3ObjectKey()))
                .thenReturn(attraction1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(attraction2Thumb.getS3ObjectKey()))
                .thenReturn(attraction2ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(sportsThumb.getS3ObjectKey()))
                .thenReturn(sportsThumbUrl);

        // when
        List<PlaceCardResponse> response = travelPlaceService.getRecommendTravelPlacesByTheme(ALL);

        // then
        assertThat(response)
                .extracting(
                        PlaceCardResponse::getPlaceName,
                        PlaceCardResponse::getThumbnailUrl
                )
                .containsExactlyInAnyOrder(
                        tuple(attractionPlace1.getPlaceName(), attraction1ThumbUrl),
                        tuple(attraction2.getPlaceName(), attraction2ThumbUrl),
                        tuple(sportsPlace.getPlaceName(), sportsThumbUrl)
                );
    }

    @Test
    @DisplayName("추천 테마 여행지 조회 - 관광지")
    void findRecommendTravelPlacesByTheme_ATTRACTIONS(){
        // given
        TravelPlace attractionPlace1 = TravelPlaceFixture.createTravelPlace(
                country,
                seoul,
                gangnam,
                attractionContentType,
                "여행지1"
        );
        TravelImage attraction1Thumb = TravelImageFixture.createTravelImage(attractionPlace1, "test1", true);
        TravelImageFixture.createTravelImage(attractionPlace1, "test2", false);
        String attraction1ThumbUrl = S3Fixture.createS3ObjectUrl(attraction1Thumb.getS3ObjectKey());

        City jeolla2 = CityFixture.createCity(country, "전라남도");
        District jeolla2District = DistrictFixture.createDistrict(jeolla2, "보성구");
        TravelPlace attractionPlace2 = TravelPlaceFixture.createTravelPlace(
                country,
                jeolla2,
                jeolla2District,
                attractionContentType,
                "전라도 여행지"
        );
        TravelImage attraction2Thumb = TravelImageFixture.createTravelImage(attractionPlace2, "test1", true);
        String attraction2ThumbUrl = S3Fixture.createS3ObjectUrl(attraction2Thumb.getS3ObjectKey());

        List<ThemePlaceRow> mockResult = new ArrayList<>(List.of(
                TravelPlaceFixture.createThemePlaceRow(attractionPlace2, attraction2Thumb.getS3ObjectKey()),
                TravelPlaceFixture.createThemePlaceRow(attractionPlace1, attraction1Thumb.getS3ObjectKey())
        ));

        when(travelPlaceRepository.findRecommendTravelPlacesByTheme(ATTRACTIONS.getApiContentTypeCode()))
                .thenReturn(mockResult);
        when(s3ObjectManager.generateS3ObjectUrl(attraction1Thumb.getS3ObjectKey()))
                .thenReturn(attraction1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(attraction2Thumb.getS3ObjectKey()))
                .thenReturn(attraction2ThumbUrl);

        // when
        List<PlaceCardResponse> response = travelPlaceService.getRecommendTravelPlacesByTheme(ATTRACTIONS);

        // then
        assertThat(response).hasSize(2)
                .extracting(
                        PlaceCardResponse::getPlaceName,
                        PlaceCardResponse::getThumbnailUrl
                )
                .containsExactlyInAnyOrder(
                        tuple(attractionPlace1.getPlaceName(), attraction1ThumbUrl),
                        tuple(attractionPlace2.getPlaceName(), attraction2ThumbUrl)
                );
    }


    @Test
    @DisplayName("추천 테마 여행지 조회 시 데이터 없는 경우")
    void findRecommendTravelPlacesByTheme_empty(){
        // given, when
        List<PlaceCardResponse> response = travelPlaceService.getRecommendTravelPlacesByTheme(FOOD);

        // then
        assertThat(response.size()).isEqualTo(0);
        assertThat(response).isEmpty();

    }


}
