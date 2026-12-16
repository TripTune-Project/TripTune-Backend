package com.triptune.attendee.repository;

import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.attendee.enums.AttendeeRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TravelAttendeeRepository extends JpaRepository<TravelAttendee, Long>, TravelAttendeeRepositoryCustom {
    boolean existsByTravelSchedule_ScheduleIdAndMember_MemberId(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId);
    Optional<TravelAttendee> findByTravelSchedule_ScheduleIdAndMember_MemberId(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId);
    int countByTravelSchedule_ScheduleId(@Param("scheduleId") Long scheduleId);
    Optional<TravelAttendee> findByTravelSchedule_ScheduleIdAndAttendeeId(@Param("scheduleId") Long scheduleId, @Param("attendeeId") Long attendeeId);


    @Query("""
        SELECT COUNT(ta) > 0
        FROM TravelAttendee ta
        WHERE ta.travelSchedule.scheduleId = :scheduleId
            AND ta.member.memberId = :memberId
            AND ta.role = :role
    """)
    boolean existsAttendee(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId, @Param("role") AttendeeRole role);


    @Modifying
    @Query("SELECT a FROM TravelAttendee a WHERE a.travelSchedule.scheduleId = :scheduleId")
    List<TravelAttendee> findAllByScheduleId(@Param("scheduleId") Long scheduleId);

    @Modifying
    @Query("SELECT a FROM TravelAttendee a WHERE a.member.memberId = :memberId")
    List<TravelAttendee> findAllByMemberId(@Param("memberId") Long memberId);

    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.travelSchedule.scheduleId = :scheduleId")
    void deleteAllByScheduleId(@Param("scheduleId") Long scheduleId);

    @Query("SELECT a.travelSchedule.scheduleId FROM TravelAttendee a WHERE a.member.memberId = :memberId AND a.role = :role")
    List<Long> findScheduleIdsByMemberIdAndRole(@Param("memberId") Long memberId, @Param("role") AttendeeRole role);

    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.member.memberId = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);

    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.travelSchedule.scheduleId in :scheduleIds")
    void deleteAllByScheduleIdIn(@Param("scheduleIds") List<Long> scheduleIds);
}
