package com.triptune.schedule.repository;

import com.triptune.schedule.dto.response.ScheduleOverviewResponse;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TravelScheduleRepositoryCustom {
    Page<ScheduleInfoQueryDto> findAllByMemberId(Pageable pageable, Long memberId);
    Page<ScheduleInfoQueryDto> findSharedByMemberId(Pageable pageable, Long memberId);
    Long countByMemberId(Long memberId);
    Long countSharedByMemberId(Long memberId);
    Page<ScheduleInfoQueryDto> searchByMemberId(Pageable pageable, String keyword, Long memberId);
    Page<ScheduleInfoQueryDto> searchSharedByMemberId(Pageable pageable, String keyword, Long memberId);
    Page<ScheduleOverviewResponse> findEnableEditByMemberId(Pageable pageable, Long memberId);
}
