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
    boolean existsByTravelSchedule_ScheduleIdAndMember_MemberId(Long scheduleId, Long memberId);
    Optional<TravelAttendee> findByTravelSchedule_ScheduleIdAndMember_MemberId(Long scheduleId, Long memberId);
    int countByTravelSchedule_ScheduleId(Long scheduleId);
    Optional<TravelAttendee> findByTravelSchedule_ScheduleIdAndAttendeeId(Long scheduleId, Long attendeeId);
    List<TravelAttendee> findAllByTravelSchedule_ScheduleId(Long scheduleId);


    @Query("""
        SELECT a
        FROM TravelAttendee a
        JOIN FETCH a.member m
        WHERE a.travelSchedule.scheduleId = :scheduleId
            and m.memberId = :memberId
    """)
    Optional<TravelAttendee> findWithMemberByScheduleIdAndMemberId(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId);

    @Query("""
        SELECT a
        FROM TravelAttendee a
        JOIN FETCH a.member m
        WHERE a.attendeeId = :attendeeId
            AND a.travelSchedule.scheduleId = :scheduleId
    """)
    Optional<TravelAttendee> findWithMemberByAttendeeIdAndScheduleId(@Param("attendeeId") Long attendeeId, @Param("scheduleId") Long scheduleId);


    @Query("""
        SELECT a
        FROM TravelAttendee a
        JOIN FETCH a.member m
        JOIN FETCH m.profileImage
        WHERE a.travelSchedule.scheduleId = :scheduleId
    """)
    List<TravelAttendee> findAllWithMemberAndProfileImage(@Param("scheduleId") Long scheduleId);


    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.travelSchedule.scheduleId = :scheduleId")
    void deleteAllByScheduleId(@Param("scheduleId") Long scheduleId);

    @Query("""
        SELECT a.travelSchedule.scheduleId
        FROM TravelAttendee a
        WHERE a.member.memberId = :memberId
            AND a.role = :role
    """)
    List<Long> findScheduleIdsByMemberIdAndRole(@Param("memberId") Long memberId, @Param("role") AttendeeRole role);

    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.member.memberId = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);

    @Modifying
    @Query("DELETE FROM TravelAttendee a WHERE a.travelSchedule.scheduleId in :scheduleIds")
    void deleteAllByScheduleIdIn(@Param("scheduleIds") List<Long> scheduleIds);


}
