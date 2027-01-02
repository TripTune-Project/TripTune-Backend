package com.triptune.schedule.service;

import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.attendee.repository.dto.AuthorQueryDto;
import com.triptune.chat.event.ChatDeleteEvent;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.response.page.PageResponse;
import com.triptune.global.response.page.SchedulePageResponse;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.util.PageUtils;
import com.triptune.global.websocket.event.EventType;
import com.triptune.global.websocket.event.ScheduleEvent;
import com.triptune.member.entity.Member;
import com.triptune.member.repository.MemberRepository;
import com.triptune.route.repository.TravelRouteRepository;
import com.triptune.schedule.dto.request.ScheduleCreateRequest;
import com.triptune.schedule.dto.request.ScheduleUpdateRequest;
import com.triptune.schedule.dto.response.*;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.schedule.exception.ConflictScheduleVersionException;
import com.triptune.schedule.exception.ForbiddenScheduleException;
import com.triptune.schedule.repository.TravelScheduleRepository;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto;
import com.triptune.travel.dto.response.PlaceResponse;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.travel.repository.dto.PlaceBasicQueryDto;
import com.triptune.travel.repository.dto.PlaceRegionQueryDto;
import com.triptune.route.repository.dto.ThumbnailQueryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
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
public class TravelScheduleService {

    private final TravelScheduleRepository travelScheduleRepository;
    private final MemberRepository memberRepository;
    private final TravelRouteRepository travelRouteRepository;
    private final TravelAttendeeRepository travelAttendeeRepository;
    private final TravelPlaceRepository travelPlaceRepository;
    private final S3ObjectManager s3ObjectManager;
    private final ApplicationEventPublisher publisher;

    public SchedulePageResponse<ScheduleInfoResponse> getAllTravelSchedules(int page, Long memberId) {
        Pageable pageable = PageUtils.schedulePageable(page);
        Page<ScheduleInfoQueryDto> scheduleInfoPage = travelScheduleRepository.findAllByMemberId(pageable, memberId);

        Set<Long> scheduleIds = extractScheduleIds(scheduleInfoPage.getContent());
        Map<Long, String> thumbnailMap = findThumbnailMap(scheduleIds);
        Map<Long, AuthorQueryDto> authorMap = findAuthorMap(scheduleIds);

        Page<ScheduleInfoResponse> responsePage = toScheduleInfoPage(scheduleInfoPage, thumbnailMap, authorMap);
        long sharedScheduleCnt = travelScheduleRepository.countSharedByMemberId(memberId);

        return SchedulePageResponse.ofAllSchedules(responsePage, sharedScheduleCnt);
    }



    public SchedulePageResponse<ScheduleInfoResponse> getSharedTravelSchedules(int page, Long memberId) {
        Pageable pageable = PageUtils.schedulePageable(page);
        Page<ScheduleInfoQueryDto> scheduleInfoPage = travelScheduleRepository.findSharedByMemberId(pageable, memberId);

        Set<Long> scheduleIds = extractScheduleIds(scheduleInfoPage.getContent());
        Map<Long, String> thumbnailMap = findThumbnailMap(scheduleIds);
        Map<Long, AuthorQueryDto> authorMap = findAuthorMap(scheduleIds);

        Page<ScheduleInfoResponse> responsePage = toScheduleInfoPage(scheduleInfoPage, thumbnailMap, authorMap);
        long totalScheduleCnt = travelScheduleRepository.countByMemberId(memberId);

        return SchedulePageResponse.ofSharedSchedules(responsePage, totalScheduleCnt);
    }


    public Page<ScheduleOverviewResponse> getEnableEditTravelSchedules(int page, Long memberId) {
        Pageable pageable = PageUtils.scheduleModalPageable(page);
        return travelScheduleRepository.findEnableEditByMemberId(pageable, memberId);
    }


    public SchedulePageResponse<ScheduleInfoResponse> searchAllTravelSchedules(int page, String keyword, Long memberId) {
        Pageable pageable = PageUtils.schedulePageable(page);
        Page<ScheduleInfoQueryDto> scheduleInfoPage = travelScheduleRepository.searchByMemberId(pageable, keyword, memberId);

        Set<Long> scheduleIds = extractScheduleIds(scheduleInfoPage.getContent());
        Map<Long, String> thumbnailMap = findThumbnailMap(scheduleIds);
        Map<Long, AuthorQueryDto> authorMap = findAuthorMap(scheduleIds);

        Page<ScheduleInfoResponse> responsePage = toScheduleInfoPage(scheduleInfoPage, thumbnailMap, authorMap);

        long totalScheduleCnt = travelScheduleRepository.countByMemberId(memberId);
        long sharedScheduleCnt = travelScheduleRepository.countSharedByMemberId(memberId);

        return SchedulePageResponse.of(responsePage, totalScheduleCnt, sharedScheduleCnt);
    }


    public SchedulePageResponse<ScheduleInfoResponse> searchSharedTravelSchedules(int page, String keyword, Long memberId) {
        Pageable pageable = PageUtils.schedulePageable(page);
        Page<ScheduleInfoQueryDto> scheduleInfoPage = travelScheduleRepository.searchSharedByMemberId(pageable, keyword, memberId);

        Set<Long> scheduleIds = extractScheduleIds(scheduleInfoPage.getContent());
        Map<Long, String> thumbnailMap = findThumbnailMap(scheduleIds);
        Map<Long, AuthorQueryDto> authorMap = findAuthorMap(scheduleIds);

        Page<ScheduleInfoResponse> responsePage = toScheduleInfoPage(scheduleInfoPage, thumbnailMap, authorMap);

        long totalScheduleCnt = travelScheduleRepository.countByMemberId(memberId);
        long sharedScheduleCnt = travelScheduleRepository.countSharedByMemberId(memberId);

        return SchedulePageResponse.of(responsePage, totalScheduleCnt, sharedScheduleCnt);
    }


    @Transactional
    public ScheduleCreateResponse createTravelSchedule(ScheduleCreateRequest createRequest, Long memberId){
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() ->  new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));

        TravelSchedule schedule = TravelSchedule.createTravelSchedule(
                createRequest.getScheduleName(),
                createRequest.getStartDate(),
                createRequest.getEndDate()
        );
        travelScheduleRepository.save(schedule);

        TravelAttendee attendee = TravelAttendee.createAuthor(schedule, member);
        travelAttendeeRepository.save(attendee);

        return ScheduleCreateResponse.from(schedule);
    }


    public ScheduleDetailResponse getScheduleDetail(Long scheduleId, int page) {
        TravelSchedule schedule = getSchedule(scheduleId);

        Pageable pageable = PageUtils.defaultPageable(page);
        Page<PlaceBasicQueryDto> placePage = travelPlaceRepository.findAllByJungGuWithoutDistance(pageable);
        Set<Long> placeIds = extractPlaceIds(placePage.getContent());

        Map<Long, PlaceRegionQueryDto> placeRegionMap = findPlaceRegionMap(placeIds);

        Page<PlaceResponse> responsePage = toPlaceResponse(placePage, placeRegionMap);
        return ScheduleDetailResponse.from(schedule, PageResponse.of(responsePage));
    }


    private Set<Long> extractPlaceIds(List<PlaceBasicQueryDto> placeBasicQueryDtos) {
        return placeBasicQueryDtos.stream()
                .map(PlaceBasicQueryDto::placeId)
                .collect(Collectors.toSet());
    }


    private Map<Long, PlaceRegionQueryDto> findPlaceRegionMap(Set<Long> placeIds) {
        if (placeIds.isEmpty()){
            return Collections.emptyMap();
        }

        List<PlaceRegionQueryDto> placeDetails = travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds);

        return placeDetails.stream()
                .collect(Collectors.toMap(PlaceRegionQueryDto::placeId, Function.identity()));
    }


    private Page<PlaceResponse> toPlaceResponse(Page<PlaceBasicQueryDto> placePage, Map<Long, PlaceRegionQueryDto> placeRegionMap) {
        List<PlaceResponse> placeResponses = placePage.getContent().stream()
                .map(place -> {
                    PlaceRegionQueryDto placeRegion = placeRegionMap.get(place.placeId());

                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(placeRegion.thumbnailS3ObjectKey());
                    return PlaceResponse.of(place, placeRegion, thumbnailUrl);
                }).toList();

        return PageUtils.createPage(
                placeResponses,
                placePage.getPageable(),
                placePage.getTotalElements()
        );
    }



    @Transactional
    public ScheduleUpdateResponse updateTravelSchedule(ScheduleUpdateRequest updateRequest, Long memberId, Long scheduleId) {
        TravelSchedule schedule = getSchedule(scheduleId);
        TravelAttendee attendee = getAttendee(scheduleId, memberId);

        validateEditPermission(attendee);
        validateScheduleVersion(schedule, updateRequest.getScheduleVersion());

        int updated = travelScheduleRepository.updateSchedule(
                scheduleId,
                updateRequest.getScheduleName(),
                updateRequest.getStartDate(),
                updateRequest.getEndDate(),
                updateRequest.getScheduleVersion()
        );

        if (updated == 0){
            throw new ConflictScheduleVersionException(
                    ErrorCode.CONFLICT_SCHEDULE_VERSION,
                    ScheduleUpdateEventResponse.from(schedule)
            );
        }

        int newScheduleVersion = updateRequest.getScheduleVersion() + 1;

        publisher.publishEvent(ScheduleEvent.of(
                scheduleId,
                EventType.SCHEDULE_UPDATED,
                ScheduleUpdateEventResponse.from(updateRequest, newScheduleVersion)
        ));

        return ScheduleUpdateResponse.of(newScheduleVersion);
    }

    private TravelSchedule getSchedule(Long scheduleId){
        return travelScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.SCHEDULE_NOT_FOUND));
    }


    private void validateEditPermission(TravelAttendee attendee){
        if (!attendee.getPermission().isEnableEdit()){
            throw new ForbiddenScheduleException(ErrorCode.FORBIDDEN_EDIT_SCHEDULE);
        }
    }


    private void validateScheduleVersion(TravelSchedule schedule, Integer newScheduleVersion) {
        if (!schedule.isValidScheduleVersion(newScheduleVersion)){
            throw new ConflictScheduleVersionException(
                    ErrorCode.CONFLICT_SCHEDULE_VERSION,
                    ScheduleUpdateEventResponse.from(schedule)
            );
        }
    }

    @Transactional
    public void deleteTravelSchedule(Long scheduleId, Long memberId) {
        TravelAttendee attendee = getAttendee(scheduleId, memberId);

        if (!attendee.getRole().isAuthor()){
            throw new ForbiddenScheduleException(ErrorCode.FORBIDDEN_DELETE_SCHEDULE);
        }

        travelAttendeeRepository.deleteAllByScheduleId(scheduleId);
        travelRouteRepository.deleteAllByScheduleId(scheduleId);
        travelScheduleRepository.deleteByScheduleId(scheduleId);

        publisher.publishEvent(new ChatDeleteEvent(List.of(scheduleId)));
    }

    private TravelAttendee getAttendee(Long scheduleId, Long memberId) {
        return travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(scheduleId, memberId)
                .orElseThrow(() -> new ForbiddenScheduleException(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE));
    }


    private Set<Long> extractScheduleIds(List<ScheduleInfoQueryDto> scheduleInfoQueryDtos) {
        return scheduleInfoQueryDtos.stream()
                .map(ScheduleInfoQueryDto::scheduleId)
                .collect(Collectors.toSet());
    }

    private Map<Long, String> findThumbnailMap(Set<Long> scheduleIds) {
        if (scheduleIds.isEmpty()){
            return Collections.emptyMap();
        }

        List<ThumbnailQueryDto> thumbnails = travelRouteRepository.findThumbnailsByScheduleIds(scheduleIds);

        Map<Long, String> thumbnailMap = new HashMap<>();
        for (ThumbnailQueryDto thumbnail : thumbnails) {
            thumbnailMap.put(thumbnail.scheduleId(), thumbnail.s3ObjectKey());
        }

        return thumbnailMap;
    }

    private Map<Long, AuthorQueryDto> findAuthorMap(Set<Long> scheduleIds) {
        if (scheduleIds.isEmpty()){
            return Collections.emptyMap();
        }

        List<AuthorQueryDto> authors = travelAttendeeRepository.findAuthorByScheduleIds(scheduleIds);

        Map<Long, AuthorQueryDto> authorMap = new HashMap<>();
        for (AuthorQueryDto author : authors) {
            authorMap.put(author.scheduleId(), author);
        }

        return authorMap;
    }

    private Page<ScheduleInfoResponse> toScheduleInfoPage(Page<ScheduleInfoQueryDto> scheduleInfoPage, Map<Long, String> thumbnailMap, Map<Long, AuthorQueryDto> authorMap){
        return scheduleInfoPage
                .map(schedule -> {
                    AuthorQueryDto author = authorMap.get(schedule.scheduleId());

                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(thumbnailMap.get(schedule.scheduleId()));
                    String authorProfileUrl = s3ObjectManager.generateS3ObjectUrl(author.profileS3ObjectKey());

                    return ScheduleInfoResponse.of(schedule, thumbnailUrl, author.nickname(), authorProfileUrl);
                });
    }



}


