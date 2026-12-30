package com.triptune.attendee.repository;

import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.attendee.repository.dto.AuthorQueryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

import static com.triptune.member.entity.QMember.member;
import static com.triptune.attendee.entity.QTravelAttendee.travelAttendee;
import static com.triptune.profile.entity.QProfileImage.profileImage;
import static com.triptune.schedule.entity.QTravelSchedule.travelSchedule;

@Repository
@RequiredArgsConstructor
public class TravelAttendeeRepositoryCustomImpl implements TravelAttendeeRepositoryCustom {

    private final JPAQueryFactory jpaQueryFactory;


    @Override
    public List<AuthorQueryDto> findAuthorByScheduleIds(Set<Long> scheduleIds) {
        return jpaQueryFactory
                .select(Projections.constructor(AuthorQueryDto.class,
                        travelSchedule.scheduleId,
                        member.nickname,
                        profileImage.s3ObjectKey))
                .from(travelAttendee)
                .join(travelAttendee.travelSchedule, travelSchedule)
                .join(travelAttendee.member, member)
                .join(travelAttendee.member.profileImage, profileImage)
                .where(
                        travelSchedule.scheduleId.in(scheduleIds),
                        travelAttendee.role.eq(AttendeeRole.AUTHOR))
                .fetch();
    }
}
