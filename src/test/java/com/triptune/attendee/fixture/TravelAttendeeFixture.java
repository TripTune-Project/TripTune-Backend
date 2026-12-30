package com.triptune.attendee.fixture;

import com.triptune.attendee.repository.dto.AuthorQueryDto;
import com.triptune.common.entity.QBaseTimeEntity;
import com.triptune.member.entity.Member;
import com.triptune.attendee.dto.request.AttendeePermissionRequest;
import com.triptune.attendee.dto.request.AttendeeRequest;
import com.triptune.attendee.dto.response.AttendeeResponse;
import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.attendee.enums.AttendeePermission;
import org.springframework.test.util.ReflectionTestUtils;

public class TravelAttendeeFixture {

    public static TravelAttendee createAuthorAttendee(TravelSchedule schedule, Member member){
        return TravelAttendee.createAuthor(schedule, member);
    }

    public static TravelAttendee createAuthorAttendeeWithId(Long attendeeId, TravelSchedule schedule, Member member){
        TravelAttendee attendee = TravelAttendee.createAuthor(schedule, member);
        ReflectionTestUtils.setField(attendee, "attendeeId", attendeeId);
        return attendee;
    }

    public static TravelAttendee createGuestAttendee(TravelSchedule schedule, Member member, AttendeePermission permission){
        return TravelAttendee.createGuest(schedule, member, permission);
    }

    public static TravelAttendee createGuestAttendeeWithId(Long attendeeId, TravelSchedule schedule, Member member, AttendeePermission permission){
        TravelAttendee attendee = TravelAttendee.createGuest(schedule, member, permission);
        ReflectionTestUtils.setField(attendee, "attendeeId", attendeeId);
        return attendee;
    }


    public static AttendeeRequest createAttendeeRequest(String email, AttendeePermission permission){
        return AttendeeRequest.builder()
                .email(email)
                .permission(permission)
                .build();
    }


    public static AttendeePermissionRequest createAttendeePermissionRequest(AttendeePermission permission) {
        return AttendeePermissionRequest.builder().permission(permission).build();
    }

    public static AttendeeResponse createAttendeeResponse(TravelAttendee attendee, String profileUrl) {
        return AttendeeResponse.of(attendee, profileUrl);
    }

    public static AuthorQueryDto createAuthorQueryDto(Long scheduleId, TravelAttendee author) {
        return new AuthorQueryDto(
                scheduleId,
                author.getMember().getNickname(),
                author.getMember().getProfileImage().getS3ObjectKey()
        );
    }
}
