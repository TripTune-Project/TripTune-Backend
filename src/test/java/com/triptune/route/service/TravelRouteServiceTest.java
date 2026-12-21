package com.triptune.route.service;

import com.triptune.common.entity.*;
import com.triptune.common.fixture.*;
import com.triptune.global.exception.CustomBadRequestException;
import com.triptune.global.response.page.RoutePageResponse;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.websocket.event.ScheduleEvent;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.attendee.fixture.TravelAttendeeFixture;
import com.triptune.route.dto.request.RouteUpdateRequest;
import com.triptune.route.dto.response.RouteCreateResponse;
import com.triptune.route.dto.response.RouteVersionResponse;
import com.triptune.route.exception.ConflictRouteVersionException;
import com.triptune.route.fixture.TravelRouteFixture;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.route.dto.request.RouteCreateRequest;
import com.triptune.route.dto.response.RouteResponse;
import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.route.entity.TravelRoute;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.attendee.enums.AttendeePermission;
import com.triptune.schedule.exception.ForbiddenScheduleException;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.route.repository.TravelRouteRepository;
import com.triptune.schedule.repository.TravelScheduleRepository;
import com.triptune.route.repository.dto.RouteQueryDto;
import com.triptune.travel.entity.TravelImage;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.ThemeType;
import com.triptune.travel.fixture.TravelImageFixture;
import com.triptune.travel.fixture.TravelPlaceFixture;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.util.PageUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.parameters.P;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TravelRouteServiceTest {
    @InjectMocks private TravelRouteService travelRouteService;
    @Mock private TravelRouteRepository travelRouteRepository;
    @Mock private TravelScheduleRepository travelScheduleRepository;
    @Mock private TravelPlaceRepository travelPlaceRepository;
    @Mock private TravelAttendeeRepository travelAttendeeRepository;
    @Mock private S3ObjectManager s3ObjectManager;
    @Mock private ApplicationEventPublisher publisher;

    private TravelSchedule schedule;

    private TravelPlace place1WithThumb;
    private TravelPlace place2WithThumb;
    private TravelPlace place3WithoutThumb;

    private TravelImage place1Thumb;
    private TravelImage place2Thumb;

    private String place1ThumbUrl;
    private String place2ThumbUrl;


    private TravelAttendee author;
    private TravelAttendee guest;

    private Member member1;
    private Member member2;

    @BeforeEach
    void setUp(){
        Country country = CountryFixture.createCountry();
        City city = CityFixture.createSeoul(country);
        District district = DistrictFixture.createDistrict(city, "중구");
        ContentType contentType = ContentTypeFixture.createContentType(ThemeType.ATTRACTIONS);

        place1WithThumb = TravelPlaceFixture.createTravelPlaceWithId(
                1L,
                country,
                city,
                district,
                contentType,
                "여행지1"
        );
        place1Thumb = TravelImageFixture.createTravelImage(place1WithThumb, "test1", true);
        place1ThumbUrl = S3Fixture.createS3ObjectUrl(place1Thumb.getS3ObjectKey());

        place2WithThumb = TravelPlaceFixture.createTravelPlaceWithId(
                2L,
                country,
                city,
                district,
                contentType,
                "여행지2"
        );
        place2Thumb = TravelImageFixture.createTravelImage(place2WithThumb, "test2", true);
        place2ThumbUrl = S3Fixture.createS3ObjectUrl(place1Thumb.getS3ObjectKey());

        place3WithoutThumb = TravelPlaceFixture.createTravelPlaceWithId(
                3L,
                country,
                city,
                district,
                contentType,
                "여행지3"
        );

        ProfileImage profileImage1 = ProfileImageFixture.createProfileImage("member1Image");
        member1 = MemberFixture.createNativeTypeMemberWithId(1L, "member1@email.com", profileImage1);

        ProfileImage profileImage2 = ProfileImageFixture.createProfileImage("member2Image");
        member2 = MemberFixture.createNativeTypeMemberWithId(2L, "member2@email.com", profileImage2);

        schedule = TravelScheduleFixture.createScheduleWithIdAndVersion(
                1L,
                "테스트1",
                1,
                2
        );

        author = TravelAttendeeFixture.createAuthorAttendee(schedule, member1);
        guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, AttendeePermission.READ);
    }


    @Test
    @DisplayName("여행 루트 조회")
    void getTravelRoutes(){
        // given
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRoute(schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRoute(schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRoute(schedule, place2WithThumb, 3);

        Pageable pageable = PageUtils.defaultPageable(1);
        List<RouteQueryDto> routes = List.of(
                TravelRouteFixture.createRouteQueryDto(route1, place1Thumb.getS3ObjectKey()),
                TravelRouteFixture.createRouteQueryDto(route2, place1Thumb.getS3ObjectKey()),
                TravelRouteFixture.createRouteQueryDto(route3, place2Thumb.getS3ObjectKey())
        );

        Page<RouteQueryDto> pageResponse = PageUtils.createPage(routes, pageable, routes.size());

        when(travelScheduleRepository.findRouteVersionById(schedule.getScheduleId()))
                .thenReturn(Optional.of(routeVersion));
        when(travelRouteRepository.findAllByScheduleId(any(Pageable.class), eq(schedule.getScheduleId())))
                .thenReturn(pageResponse);
        when(s3ObjectManager.generateS3ObjectUrl(place1Thumb.getS3ObjectKey()))
                .thenReturn(place1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(place2Thumb.getS3ObjectKey()))
                .thenReturn(place2ThumbUrl);

        // when
        RoutePageResponse<RouteResponse> response = travelRouteService.getTravelRoutes(schedule.getScheduleId(), 1);

        // then
        assertThat(response.getTotalElements()).isEqualTo(schedule.getTravelRoutes().size());
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion);
        assertThat(response.getContent())
                .extracting(
                        RouteResponse::getPlaceName,
                        RouteResponse::getThumbnailUrl,
                        RouteResponse::getRouteOrder
                )
                .containsExactly(
                        tuple(route1.getTravelPlace().getPlaceName(), place1ThumbUrl, route1.getRouteOrder()),
                        tuple(route2.getTravelPlace().getPlaceName(), place1ThumbUrl, route2.getRouteOrder()),
                        tuple(route3.getTravelPlace().getPlaceName(), place2ThumbUrl, route3.getRouteOrder())
                );
    }


    @Test
    @DisplayName("여행 루트 조회 시 여행지 데이터 없는 경우")
    void getTravelRoutes_scheduleNotFound(){
        // given
        when(travelScheduleRepository.findRouteVersionById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.getTravelRoutes(1004L, 1));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
    }

    @Test
    @DisplayName("여행 루트 조회 시 저장된 여행 루트 데이터 없는 경우")
    void getTravelRoutes_emptyResult(){
        // given
        Page<RouteQueryDto> page = PageUtils.createPage(
                Collections.emptyList(),
                PageUtils.defaultPageable(1),
                0
        );

        when(travelScheduleRepository.findRouteVersionById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule.getRouteVersion()));
        when(travelRouteRepository.findAllByScheduleId(any(Pageable.class), eq(schedule.getScheduleId())))
                .thenReturn(page);

        // when
        RoutePageResponse<RouteResponse> response = travelRouteService.getTravelRoutes(schedule.getScheduleId(), 1);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }

    @Test
    @DisplayName("여행 루트 생성")
    void createTravelRoute(){
        // given
        int routeVersion = schedule.getRouteVersion();

        TravelRouteFixture.createRoute(schedule, place1WithThumb, 1);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 2);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 3);

        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                routeVersion
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelPlaceRepository.findById(place3WithoutThumb.getPlaceId()))
                .thenReturn(Optional.of(place3WithoutThumb));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);
        when(travelRouteRepository.findLastRouteOrder(schedule.getScheduleId()))
                .thenReturn(3);

        // when
        RouteCreateResponse response = travelRouteService.createTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request);

        // then
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("여행 루트 생성 시 처음 저장인 경우")
    void createTravelRoute_first(){
        // given
        int routeVersion = schedule.getRouteVersion();

        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                routeVersion
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelPlaceRepository.findById(place3WithoutThumb.getPlaceId()))
                .thenReturn(Optional.of(place3WithoutThumb));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);
        when(travelRouteRepository.findLastRouteOrder(schedule.getScheduleId()))
                .thenReturn(0);

        // when
        RouteCreateResponse response
                = travelRouteService.createTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request);

        // then
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 생성 시 접근 권한이 없어 예외 발생")
    void createTravelRoute_forbiddenAccess(){
        // given
        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                schedule.getRouteVersion()
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());


        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.createTravelRoute(schedule.getScheduleId(), 1004L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 생성 시 편집 권한이 없어 예외 발생")
    void createTravelRoute_forbiddenEdit(){
        // given
        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                schedule.getRouteVersion()
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.createTravelRoute(schedule.getScheduleId(), member2.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_EDIT_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 마지막 루트에 여행지 추가 시 일정 데이터 없어 예외 발생")
    void createTravelRoute_scheduleNotFound(){
        // given
        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                schedule.getRouteVersion()
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(1004L, member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.createTravelRoute(1004L, member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 생성 시 여행지 데이터 없어 예외 발생")
    void createTravelRoute_placeNotFound(){
        // given
        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                schedule.getRouteVersion()
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelPlaceRepository.findById(place3WithoutThumb.getPlaceId()))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.createTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.PLACE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 생성 시 요청값에서 여행루트 충돌로 예외 발생")
    void createTravelRoute_conflictRequestRouteVersion(){
        // given
        int routeVersion = schedule.getRouteVersion();

        TravelRouteFixture.createRoute(schedule, place1WithThumb, 1);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 2);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 3);

        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                routeVersion+1
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));

        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.createTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 생성 시 여행루트 증가에서 충돌로 예외 발생")
    void createTravelRoute_conflictSQLRouteVersion(){
        // given
        int routeVersion = schedule.getRouteVersion();

        TravelRouteFixture.createRoute(schedule, place1WithThumb, 1);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 2);
        TravelRouteFixture.createRoute(schedule, place2WithThumb, 3);

        RouteCreateRequest request = TravelRouteFixture.createRouteCreateRequest(
                place3WithoutThumb.getPlaceId(),
                routeVersion
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelPlaceRepository.findById(place3WithoutThumb.getPlaceId()))
                .thenReturn(Optional.of(place3WithoutThumb));
        when(travelScheduleRepository.increaseRouteVersion(1L, routeVersion))
                .thenReturn(0);

        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.createTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정")
    void updateTravelRoute() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRouteWithId(3L, schedule, place2WithThumb, 3);

        List<TravelRoute> routes = new ArrayList<>(List.of(route1, route2, route3));

        List<Long> routeIds = new ArrayList<>(List.of(route3.getRouteId(), route2.getRouteId(), route1.getRouteId()));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(routeVersion, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);

        // when
        RouteVersionResponse response = travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request);

        // then
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        assertThat(route3.getRouteOrder()).isEqualTo(1);
        assertThat(route2.getRouteOrder()).isEqualTo(2);
        assertThat(route1.getRouteOrder()).isEqualTo(3);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 - 저장된 데이터 1개인 경우")
    void updateTravelRoute_one() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        List<TravelRoute> routes = new ArrayList<>(List.of(route1));

        List<Long> routeIds = new ArrayList<>(List.of(route1.getRouteId()));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(routeVersion, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);

        // when
        RouteVersionResponse response = travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request);

        // then
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        assertThat(route1.getRouteOrder()).isEqualTo(1);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 접근 권한이 없어 예외 발생")
    void updateTravelRoute_forbiddenAccess(){
        // given
        List<Long> routeIds = new ArrayList<>(List.of(3L, 2L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), 1004L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 수정 시 편집 권한이 없어 예외 발생")
    void updateTravelRoute_forbiddenEdit(){
        // given
        List<Long> routeIds = new ArrayList<>(List.of(3L, 2L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member2.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_EDIT_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }



    @Test
    @DisplayName("여행 루트 수정 시 일정 데이터 존재하지 않아 예외 발생")
    void updateTravelRoute_scheduleNotFound() {
        List<Long> routeIds = new ArrayList<>(List.of(3L, 2L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(1004L, member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.updateTravelRoute(1004L, member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 저장된 데이터 갯수와 일치하지 않아 예외 발생")
    void updateTravelRoute_sizeMismatch() {
        List<TravelRoute> routes = new ArrayList<>(List.of(
                TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1),
                TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2))
        );

        List<Long> routeIds = new ArrayList<>(List.of(3L, 2L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }

    @Test
    @DisplayName("여행 루트 수정 시 저장된 데이터와 일치하지 않아 예외 발생")
    void updateTravelRoute_savedMismatch() {
        List<TravelRoute> routes = new ArrayList<>(List.of(
                TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1),
                TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2))
        );

        List<Long> routeIds = new ArrayList<>(List.of(1004L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 수정 시 요청값에 routeId 중복이 들어와 예외 발생")
    void updateTravelRoute_duplicatedRouteIds() {
        List<TravelRoute> routes = new ArrayList<>(List.of(
                TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1),
                TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2))
        );

        List<Long> routeIds = new ArrayList<>(List.of(1L, 1L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));

    }


    @Test
    @DisplayName("여행 루트 수정 시 여행 루트 ID 목록 리스트가 비어있는 경우 예외 발생")
    void updateTravelRoute_emptyRouteIds() {
        List<TravelRoute> routes = new ArrayList<>(List.of(
                TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1),
                TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2))
        );

        List<Long> routeIds = Collections.emptyList();
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 저장된 여행 루트가 없는 경우 예외 발생")
    void updateTravelRoute_emptySavedRoutes() {
        List<Long> routeIds = new ArrayList<>(List.of(1L, 2L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(Collections.emptyList());

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 저장된 여행 루트가 없고 요청에 빈 리스트로 예외 발생")
    void updateTravelRoute_emptySavedRoutesAndRouteIds() {
        List<Long> routeIds = Collections.emptyList();
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(2, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(Collections.emptyList());

        // when
        CustomBadRequestException fail = assertThrows(CustomBadRequestException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_MISMATCH);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 요청에 여행 루트 버전 충돌로 예외 발생")
    void updateTravelRoute_conflictRequestRouteVersion() {
        int routeVersion = schedule.getRouteVersion();

        List<Long> routeIds = new ArrayList<>(List.of(1L, 2L, 3L));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(routeVersion+1, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 수정 시 쿼리에 여행 루트 충돌로 예외 발생")
    void updateTravelRoute_conflictSQLRouteVersion() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRouteWithId(3L, schedule, place2WithThumb, 3);

        List<TravelRoute> routes = new ArrayList<>(List.of(route1, route2, route3));

        List<Long> routeIds = new ArrayList<>(List.of(route3.getRouteId(), route2.getRouteId(), route1.getRouteId()));
        RouteUpdateRequest request = TravelRouteFixture.createRouteUpdateRequest(routeVersion, routeIds);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(routes);
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(0);

        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.updateTravelRoute(schedule.getScheduleId(), member1.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("여행 루트 삭제 - 첫번째 위치한 여행루트인 경우")
    void deleteTravelRoute_first() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRouteWithId(3L, schedule, place2WithThumb, 3);

        List<TravelRoute> routes = new ArrayList<>(List.of(route2, route3));

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findByRouteIdAndTravelSchedule_ScheduleId(route1.getRouteId(), schedule.getScheduleId()))
                .thenReturn(Optional.of(route1));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);
        when(travelRouteRepository.findRoutesAfterOrder(schedule.getScheduleId(), route1.getRouteOrder()))
                .thenReturn(routes);

        // when
        RouteVersionResponse response = travelRouteService.deleteTravelRoute(
                schedule.getScheduleId(),
                member1.getMemberId(),
                route1.getRouteId(),
                routeVersion
        );

        // then
        verify(travelRouteRepository).delete(route1);
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        assertThat(route2.getRouteOrder()).isEqualTo(1);
        assertThat(route3.getRouteOrder()).isEqualTo(2);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 - 중간에 위치한 여행루트인 경우")
    void deleteTravelRoute_middle() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRouteWithId(3L, schedule, place2WithThumb, 3);

        List<TravelRoute> routes = new ArrayList<>(List.of(route3));


        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findByRouteIdAndTravelSchedule_ScheduleId(route2.getRouteId(), schedule.getScheduleId()))
                .thenReturn(Optional.of(route2));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);
        when(travelRouteRepository.findRoutesAfterOrder(schedule.getScheduleId(), route2.getRouteOrder()))
                .thenReturn(routes);

        // when
        RouteVersionResponse response = travelRouteService.deleteTravelRoute(
                schedule.getScheduleId(),
                member1.getMemberId(),
                route2.getRouteId(),
                routeVersion
        );

        // then
        verify(travelRouteRepository).delete(route2);
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        assertThat(route1.getRouteOrder()).isEqualTo(1);
        assertThat(route3.getRouteOrder()).isEqualTo(2);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 - 마지막에 위치한 여행루트인 경우")
    void deleteTravelRoute_last() {
        int routeVersion = schedule.getRouteVersion();

        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);
        TravelRoute route2 = TravelRouteFixture.createRouteWithId(2L, schedule, place1WithThumb, 2);
        TravelRoute route3 = TravelRouteFixture.createRouteWithId(3L, schedule, place2WithThumb, 3);

        List<TravelRoute> routes = Collections.emptyList();


        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findByRouteIdAndTravelSchedule_ScheduleId(route3.getRouteId(), schedule.getScheduleId()))
                .thenReturn(Optional.of(route3));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(1);
        when(travelRouteRepository.findRoutesAfterOrder(schedule.getScheduleId(), route3.getRouteOrder()))
                .thenReturn(routes);

        // when
        RouteVersionResponse response = travelRouteService.deleteTravelRoute(
                schedule.getScheduleId(),
                member1.getMemberId(),
                route3.getRouteId(),
                routeVersion
        );

        // then
        verify(travelRouteRepository).delete(route3);
        assertThat(response.getRouteVersion()).isEqualTo(routeVersion+1);
        assertThat(route1.getRouteOrder()).isEqualTo(1);
        assertThat(route2.getRouteOrder()).isEqualTo(2);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 시 접근 권한이 없어 예외 발생")
    void deleteTravelRoute_forbiddenAccess() {
        // given
        int routeVersion = schedule.getRouteVersion();
        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.deleteTravelRoute(
                        schedule.getScheduleId(),
                        1004L,
                        route1.getRouteId(),
                        routeVersion
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 시 편집 권한이 없어 예외 발생")
    void deleteTravelRoute_forbiddenEdit() {
        // given
        int routeVersion = schedule.getRouteVersion();
        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        ForbiddenScheduleException fail = assertThrows(ForbiddenScheduleException.class,
                () -> travelRouteService.deleteTravelRoute(
                        schedule.getScheduleId(),
                        member2.getMemberId(),
                        route1.getRouteId(),
                        routeVersion
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_EDIT_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 시 일정 데이터 존재하지 않아 예외 발생")
    void deleteTravelRoute_scheduleNotFound() {
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(1004L, member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.deleteTravelRoute(
                        1004L,
                        member1.getMemberId(),
                        1L,
                        schedule.getRouteVersion()
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("여행 루트 삭제 시 요청값에 여행루트 버전 충돌로 예외 발생")
    void deleteTravelRoute_conflictRequestRouteVersion() {
        // given
        int routeVersion = schedule.getRouteVersion();
        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));

        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.deleteTravelRoute(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        route1.getRouteId(),
                        routeVersion+1
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("여행 루트 삭제 시 여행 루트를 찾을 수 없어 예외 발생")
    void deleteTravelRoute_routeNotFound() {
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findByRouteIdAndTravelSchedule_ScheduleId(1004L, schedule.getScheduleId()))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelRouteService.deleteTravelRoute(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        1004L,
                        schedule.getRouteVersion()
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ROUTE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("여행 루트 삭제 시 쿼리에서 여행루트 버전 충돌로 예외 발생")
    void deleteTravelRoute_conflictSQLRouteVersion() {
        int routeVersion = schedule.getRouteVersion();
        TravelRoute route1 = TravelRouteFixture.createRouteWithId(1L, schedule, place1WithThumb, 1);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(travelRouteRepository.findByRouteIdAndTravelSchedule_ScheduleId(route1.getRouteId(), schedule.getScheduleId()))
                .thenReturn(Optional.of(route1));
        when(travelScheduleRepository.increaseRouteVersion(schedule.getScheduleId(), routeVersion))
                .thenReturn(0);

        // when
        ConflictRouteVersionException fail = assertThrows(ConflictRouteVersionException.class,
                () -> travelRouteService.deleteTravelRoute(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        route1.getRouteId(),
                        routeVersion
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.CONFLICT_ROUTE_VERSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }
}
