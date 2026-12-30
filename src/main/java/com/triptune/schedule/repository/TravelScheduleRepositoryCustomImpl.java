package com.triptune.schedule.repository;

import com.querydsl.core.types.ConstructorExpression;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.attendee.entity.QTravelAttendee;
import com.triptune.attendee.enums.AttendeePermission;
import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.global.util.PageUtils;
import com.triptune.member.entity.QMember;
import com.triptune.schedule.dto.response.ScheduleOverviewResponse;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto2;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

import static com.triptune.attendee.entity.QTravelAttendee.travelAttendee;
import static com.triptune.schedule.entity.QTravelSchedule.travelSchedule;

@Repository
@RequiredArgsConstructor
public class TravelScheduleRepositoryCustomImpl implements TravelScheduleRepositoryCustom {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public Page<ScheduleInfoQueryDto> findAllByMemberId(Pageable pageable, Long memberId) {
        List<ScheduleInfoQueryDto> travelSchedules = jpaQueryFactory
                .select(selectScheduleInfo())
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .on(memberIdEq(memberId))
                .orderBy(
                        travelSchedule.updatedAt.desc(),
                        travelSchedule.scheduleId.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();


        long totalElements = countByMemberId(memberId);

        return PageUtils.createPage(travelSchedules, pageable, totalElements);
    }


    @Override
    public Long countByMemberId(Long memberId) {
        return countTotalElements(memberIdEq(memberId));
    }


    @Override
    public Page<ScheduleInfoQueryDto> findSharedByMemberId(Pageable pageable, Long memberId) {
        List<ScheduleInfoQueryDto> travelSchedules = jpaQueryFactory
                .select(selectScheduleInfo())
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .on(memberIdEq(memberId))
                .where(isSharedSchedule())
                .orderBy(
                        travelSchedule.updatedAt.desc(),
                        travelSchedule.scheduleId.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();


        long totalElements = countSharedByMemberId(memberId);

        return PageUtils.createPage(travelSchedules, pageable, totalElements);
    }


    @Override
    public Long countSharedByMemberId(Long memberId) {
        return countTotalElements(memberIdEq(memberId), isSharedSchedule());
    }

    @Override
    public Page<ScheduleInfoQueryDto> searchByMemberId(Pageable pageable, String keyword, Long memberId) {
        List<ScheduleInfoQueryDto> content = jpaQueryFactory
                .select(selectScheduleInfo())
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .on(memberIdEq(memberId))
                .where(scheduleNameContains(keyword))
                .orderBy(
                        accuracyOrder(keyword),
                        travelSchedule.updatedAt.desc(),
                        travelSchedule.scheduleId.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(memberIdEq(memberId), scheduleNameContains(keyword));

        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<ScheduleInfoQueryDto> searchSharedByMemberId(Pageable pageable, String keyword, Long memberId) {
        List<ScheduleInfoQueryDto> content = jpaQueryFactory
                .select(selectScheduleInfo())
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .on(memberIdEq(memberId))
                .where(
                        isSharedSchedule(),
                        scheduleNameContains(keyword))
                .orderBy(
                        accuracyOrder(keyword),
                        travelSchedule.updatedAt.desc(),
                        travelSchedule.scheduleId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();


        long totalElements = countTotalElements(memberIdEq(memberId), isSharedSchedule(), scheduleNameContains(keyword));
        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<ScheduleOverviewResponse> findEnableEditByMemberId(Pageable pageable, Long memberId) {
        QTravelAttendee authorAttendee = new QTravelAttendee("authorAttendee");
        QMember authorMember = new QMember("authorMember");

        List<ScheduleOverviewResponse> contents = jpaQueryFactory
                .select(Projections.constructor(ScheduleOverviewResponse.class,
                        travelSchedule.scheduleId,
                        travelSchedule.scheduleName,
                        travelSchedule.startDate,
                        travelSchedule.endDate,
                        authorMember.nickname,
                        travelSchedule.routeVersion))
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .join(travelSchedule.travelAttendees, authorAttendee)
                .on(authorAttendee.role.eq(AttendeeRole.AUTHOR))
                .join(authorAttendee.member, authorMember)
                .where(memberIdEq(memberId),
                        canEditPermission())
                .orderBy(travelSchedule.updatedAt.desc(),
                        travelSchedule.scheduleId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(memberIdEq(memberId), canEditPermission());
        return PageUtils.createPage(contents, pageable, totalElements);
    }


    private Long countTotalElements(BooleanExpression... conditions){
        return jpaQueryFactory
                .select(travelSchedule.scheduleId.countDistinct())
                .from(travelSchedule)
                .join(travelSchedule.travelAttendees, travelAttendee)
                .where(conditions)
                .fetchOne();
    }


    private ConstructorExpression<ScheduleInfoQueryDto> selectScheduleInfo(){
        return Projections.constructor(ScheduleInfoQueryDto.class,
                travelSchedule.scheduleId,
                travelAttendee.role,
                travelSchedule.scheduleName,
                travelSchedule.startDate,
                travelSchedule.endDate,
                travelSchedule.createdAt,
                travelSchedule.updatedAt);
    }


    private BooleanExpression memberIdEq(Long memberId){
        return travelAttendee.member.memberId.eq(memberId);
    }


    private BooleanExpression canEditPermission(){
        return travelAttendee.permission.in(
                AttendeePermission.ALL,
                AttendeePermission.EDIT
        );
    }


    private BooleanExpression isSharedSchedule(){
        return travelSchedule.travelAttendees.size().goe(2);
    }


    private BooleanExpression scheduleNameContains(String keyword){
        return travelSchedule.scheduleName.contains(keyword);
    }


    private OrderSpecifier<Integer> accuracyOrder(String keyword){
        return new CaseBuilder()
                .when(travelSchedule.scheduleName.eq(keyword)).then(0)
                .when(travelSchedule.scheduleName.startsWith(keyword)).then(1)
                .when(travelSchedule.scheduleName.endsWith(keyword)).then(2)
                .when(travelSchedule.scheduleName.contains(keyword)).then(3)
                .otherwise(4)
                .asc();
    }


}
