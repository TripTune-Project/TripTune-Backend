package com.triptune.attendee.service;

import com.triptune.common.fixture.S3Fixture;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.websocket.event.ScheduleEvent;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.repository.MemberRepository;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.repository.ProfileImageRepository;
import com.triptune.attendee.fixture.TravelAttendeeFixture;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.attendee.dto.request.AttendeePermissionRequest;
import com.triptune.attendee.dto.request.AttendeeRequest;
import com.triptune.attendee.dto.response.AttendeeResponse;
import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.attendee.enums.AttendeePermission;
import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.attendee.exception.ConflictAttendeeException;
import com.triptune.attendee.exception.ForbiddenAttendeeException;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.schedule.repository.TravelScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.triptune.attendee.enums.AttendeePermission.READ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TravelAttendeeServiceTest {
    @InjectMocks private TravelAttendeeService travelAttendeeService;
    @Mock private TravelAttendeeRepository travelAttendeeRepository;
    @Mock private TravelScheduleRepository travelScheduleRepository;
    @Mock private ProfileImageRepository profileImageRepository;
    @Mock private ApplicationEventPublisher publisher;
    @Mock private MemberRepository memberRepository;
    @Mock private S3ObjectManager s3ObjectManager;

    private TravelSchedule schedule;

    private Member member1;
    private String member1ProfileUrl;
    private Member member2;
    private String member2ProfileUrl;
    private Member member3;

    private TravelAttendee author;

    @BeforeEach
    void setUp(){
        ProfileImage profileImage1 = ProfileImageFixture.createProfileImage("member1Image");
        member1ProfileUrl = S3Fixture.createS3ObjectUrl(profileImage1.getS3ObjectKey());
        member1 = MemberFixture.createNativeTypeMemberWithId(1L,  "member1@email.com", profileImage1);

        ProfileImage profileImage2 = ProfileImageFixture.createProfileImage("member2Image");
        member2ProfileUrl = S3Fixture.createS3ObjectUrl(profileImage2.getS3ObjectKey());
        member2 = MemberFixture.createNativeTypeMemberWithId(2L, "member2@email.com", profileImage2);

        ProfileImage profileImage3 = ProfileImageFixture.createProfileImage("member3Image");
        member3 = MemberFixture.createNativeTypeMemberWithId(3L, "member3@email.com", profileImage3);

        schedule = TravelScheduleFixture.createScheduleWithId(1L, "테스트1");

        author = TravelAttendeeFixture.createAuthorAttendeeWithId(1L, schedule, member1);
    }

    @Test
    @DisplayName("일정 참석자 조회")
    void getAttendeesByScheduleId(){
        // given
        List<TravelAttendee> travelAttendees = List.of(
                TravelAttendeeFixture.createAuthorAttendee(schedule, member1),
                TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ)
        );

        when(travelAttendeeRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(travelAttendees);
        when(s3ObjectManager.generateS3ObjectUrl(member1.getProfileImage().getS3ObjectKey()))
                .thenReturn(member1ProfileUrl);
        when(s3ObjectManager.generateS3ObjectUrl(member2.getProfileImage().getS3ObjectKey()))
                .thenReturn(member2ProfileUrl);

        // when
        List<AttendeeResponse> response = travelAttendeeService.getAttendeesByScheduleId(schedule.getScheduleId());

        // then
        assertThat(response.size()).isEqualTo(2);
        assertThat(response)
                .extracting(
                        AttendeeResponse::getNickname,
                        AttendeeResponse::getRole,
                        AttendeeResponse::getProfileUrl
                )
                .containsExactly(
                        tuple(
                                member1.getNickname(),
                                AttendeeRole.AUTHOR,
                                member1ProfileUrl
                        ),
                        tuple(
                                member2.getNickname(),
                                AttendeeRole.GUEST,
                                member2ProfileUrl
                        )
                );
    }

    @Test
    @DisplayName("일정 참석자 조회 시 데이터 없는 경우")
    void getAttendeesByScheduleId_emptyResult(){
        // given
        when(travelAttendeeRepository.findAllByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(Collections.emptyList());

        // when
        List<AttendeeResponse> response = travelAttendeeService.getAttendeesByScheduleId(schedule.getScheduleId());

        // then
        assertThat(response.size()).isEqualTo(0);
    }


    @Test
    @DisplayName("일정 참석자 추가")
    void createAttendee(){
        // given
        Member newMember = MemberFixture.createNativeTypeMemberWithId(
                1004L,
                "newMember@email.com",
                ProfileImageFixture.createProfileImage("newMember")
        );

        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                newMember.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.countByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(4);
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(newMember));
        when(travelAttendeeRepository.existsByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), newMember.getMemberId()))
                .thenReturn(false);


        // when, then
        assertDoesNotThrow(
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        request
                )
        );

        verify(publisher).publishEvent(any(ScheduleEvent.class));

    }



    @Test
    @DisplayName("일정 참석자 추가 시 참석자 정보 없어 예외 발생")
    void createAttendee_forbiddenAccess(){
        // given
        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member3.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when, then
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        1004L,
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("일정 참석자 추가 시 작성자가 아닌 사람의 요청으로 예외 발생")
    void createAttendee_forbiddenNotAuthor(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member3.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when, then
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        member2.getMemberId(),
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_SHARE_ATTENDEE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("일정 참석자 추가 시 일정 찾을 수 없어 예외 발생")
    void createAttendee_scheduleNotFound(){
        // given
        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member3.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(1004L, member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when, then
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () ->  travelAttendeeService.createAttendee(
                        1004L,
                        member1.getMemberId(),
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("일정 참석자 추가 시 참석자 정보를 찾을 수 없어 예외 발생")
    void createAttendee_forbiddenNotAttendee(){
        // given
        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member3.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(anyLong()))
                .thenReturn(Optional.of(schedule));
        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        // when, then
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("일정 참석자 추가 시 이미 참석자로 존재해 예외 발생")
    void createAttendee_alreadyAttendee(){
        // given
        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member2.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(member2));
        when(travelAttendeeRepository.existsByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(true);


        // when, then
        ConflictAttendeeException fail = assertThrows(ConflictAttendeeException.class,
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_ATTENDEE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("일정 참석자 추가 시 참석자 5명 넘어 예외 발생")
    void createAttendee_overFiveAttendee() {
        // given
        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(
                member3.getEmail(),
                AttendeePermission.CHAT
        );

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelScheduleRepository.findById(schedule.getScheduleId()))
                .thenReturn(Optional.of(schedule));
        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(member2));
        when(travelAttendeeRepository.existsByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(false);
        when(travelAttendeeRepository.countByTravelSchedule_ScheduleId(schedule.getScheduleId()))
                .thenReturn(5);

        // when, then
        ConflictAttendeeException fail = assertThrows(ConflictAttendeeException.class,
                () ->  travelAttendeeService.createAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        request
                )
        );

        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.OVER_ATTENDEE_NUMBER);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("일정 참석자 접근 권한 수정")
    void updateAttendeePermission(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendeeWithId(1L, schedule, member2, READ);

        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), guest.getAttendeeId()))
                .thenReturn(Optional.of(guest));

        // when
        assertDoesNotThrow(
                () -> travelAttendeeService.updateAttendeePermission(
                        request,
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        guest.getAttendeeId()
                )
        );

        // then
        assertThat(guest.getPermission()).isEqualTo(READ);
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("일정 참석자 허용 권한 수정 시 참석자 접근 권한 없어 예외 발생")
    void updateAttendeePermission_forbiddenAccess(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.empty());

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.updateAttendeePermission(
                        request,
                        schedule.getScheduleId(),
                        member2.getMemberId(),
                        guest.getAttendeeId()
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 참석자 허용 권한 수정 시 요청자가 작성자가 아니여서 예외 발생")
    void updateAttendeePermission_forbiddenNotAuthor(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.updateAttendeePermission(
                        request,
                        schedule.getScheduleId(),
                        member2.getMemberId(),
                        guest.getAttendeeId()
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_UPDATE_ATTENDEE_PERMISSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 참석자 접근 권한 수정 시 참석자가 정보가 없어 예외 발생")
    void updateAttendeePermission_attendeeNotFound(){
        // given
        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelAttendeeService.updateAttendeePermission(
                        request,
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        1004L
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ATTENDEE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("일정 참석자 허용 권한 수정 시 작성자의 접근 권한 수정 시도로 예외 발생")
    void updateAttendeePermission_forbiddenUpdateAuthorPermission(){
        // given
        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), author.getAttendeeId()))
                .thenReturn(Optional.of(author));

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.updateAttendeePermission(
                        request,
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        author.getAttendeeId()
                )
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_UPDATE_AUTHOR_PERMISSION);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }



    @Test
    @DisplayName("일정 나가기")
    void leaveAttendee(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        assertDoesNotThrow(
                () -> travelAttendeeService.leaveAttendee(schedule.getScheduleId(), member2.getMemberId()));

        // then
        verify(travelAttendeeRepository).delete(any(TravelAttendee.class));
        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 나가기 요청 시 참가자 정보가 없어 예외 발생")
    void leaveAttendee_forbiddenAttendee(){
        // given
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.leaveAttendee(schedule.getScheduleId(), 1004L));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 나가기 요청 시 요청자가 작성자여서 예외 발생")
    void leaveAttendee_forbiddenAuthor(){
        // given
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.leaveAttendee(schedule.getScheduleId(), member1.getMemberId()));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_LEAVE_AUTHOR);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 내보내기")
    void removeAttendee(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendeeWithId(1L, schedule, member2, READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), guest.getAttendeeId()))
                .thenReturn(Optional.of(guest));

        // when, then
        assertDoesNotThrow(() -> travelAttendeeService.removeAttendee(
                schedule.getScheduleId(),
                member1.getMemberId(),
                guest.getAttendeeId()
        ));

        verify(publisher).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 내보내기 시 접근 권한 없어 예외 발생")
    void removeAttendee_forbiddenAccess(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.removeAttendee(
                        schedule.getScheduleId(),
                        1004L,
                        guest.getAttendeeId())
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 내보내기 시 작성자 요청이 아니여서 예외 발생")
    void removeAttendee_forbiddenNotAuthor(){
        // given
        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule, member2, READ);

        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member2.getMemberId()))
                .thenReturn(Optional.of(guest));

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.removeAttendee(
                        schedule.getScheduleId(),
                        member2.getMemberId(),
                        guest.getAttendeeId())
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_REMOVE_ATTENDEE);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

    @Test
    @DisplayName("일정 내보내기 시 참석자를 찾을 수 없어 예외 발생")
    void removeAttendee_attendeeNotFound(){
        // given
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), 1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> travelAttendeeService.removeAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        1004L)
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ATTENDEE_NOT_FOUND);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }


    @Test
    @DisplayName("일정 내보내기 시 작성자 내보내기 시도로 예외 발생")
    void removeAttendee_forbiddenRemoveAuthor(){
        // given
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndMember_MemberId(schedule.getScheduleId(), member1.getMemberId()))
                .thenReturn(Optional.of(author));
        when(travelAttendeeRepository.findByTravelSchedule_ScheduleIdAndAttendeeId(schedule.getScheduleId(), author.getAttendeeId()))
                .thenReturn(Optional.of(author));

        // when
        ForbiddenAttendeeException fail = assertThrows(ForbiddenAttendeeException.class,
                () -> travelAttendeeService.removeAttendee(
                        schedule.getScheduleId(),
                        member1.getMemberId(),
                        author.getAttendeeId())
        );

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_LEAVE_AUTHOR);
        verify(publisher, never()).publishEvent(any(ScheduleEvent.class));
    }

}
