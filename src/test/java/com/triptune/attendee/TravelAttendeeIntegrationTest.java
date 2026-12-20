package com.triptune.attendee;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.triptune.common.fixture.S3Fixture;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.message.SuccessCode;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.security.SecurityTestUtils;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.repository.MemberRepository;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.repository.ProfileImageRepository;
import com.triptune.attendee.dto.request.AttendeePermissionRequest;
import com.triptune.attendee.dto.request.AttendeeRequest;
import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.attendee.fixture.TravelAttendeeFixture;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.schedule.repository.TravelScheduleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static com.triptune.attendee.enums.AttendeePermission.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
@AutoConfigureMockMvc
@ActiveProfiles("h2")
public class TravelAttendeeIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TravelScheduleRepository travelScheduleRepository;
    @Autowired private TravelAttendeeRepository travelAttendeeRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private ProfileImageRepository profileImageRepository;
    @Autowired private S3ObjectManager s3ObjectManager;
    @Autowired private EntityManager em;

    private TravelSchedule schedule1;
    private TravelSchedule schedule2;

    private Member member1;
    private Member member2;
    private Member member3;

    private String member1ProfileUrl;
    private String member2ProfileUrl;


    @BeforeEach
    void setUp(){
        ProfileImage profileImage1 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member1Image"));
        member1 = memberRepository.save(MemberFixture.createNativeTypeMember("member1@email.com", profileImage1));
        member1ProfileUrl = S3Fixture.createS3ObjectUrl(profileImage1.getS3ObjectKey());

        ProfileImage profileImage2 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member2Image"));
        member2 = memberRepository.save(MemberFixture.createNativeTypeMember("member2@email.com", profileImage2));
        member2ProfileUrl = S3Fixture.createS3ObjectUrl(profileImage2.getS3ObjectKey());

        ProfileImage profileImage3 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member3Image"));
        member3 = memberRepository.save(MemberFixture.createNativeTypeMember("member3@email.com", profileImage3));

        schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트1"));
        schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트2"));
    }

    @Test
    @DisplayName("일정 참석자 조회")
    void getAttendees() throws Exception {
        // given
        TravelAttendee author = travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest1 = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member3, ALL));

        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(get("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId()))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].nickname").value(member1.getNickname()))
                .andExpect(jsonPath("$.data[0].profileUrl").value(member1ProfileUrl))
                .andExpect(jsonPath("$.data[0].permission").value(author.getPermission().name()))
                .andExpect(jsonPath("$.data[1].nickname").value(member2.getNickname()))
                .andExpect(jsonPath("$.data[1].profileUrl").value(member2ProfileUrl))
                .andExpect(jsonPath("$.data[1].permission").value(guest1.getPermission().name()));

    }

    @Test
    @DisplayName("일정 참석자 조회 시 일정 데이터 존재하지 않아 예외 발생")
    void getAttendees_scheduleNotFound() throws Exception {
        // given
        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(get("/api/schedules/{scheduleId}/attendees", 1000L))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE.getMessage()));

    }

    @Test
    @DisplayName("일정 참석자 조회 시 접근 권한이 없어 예외 발생")
    void getAttendees_forbiddenAccess() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        SecurityTestUtils.mockAuthentication(member3);

        // when, then
        mockMvc.perform(get("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId()))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE.getMessage()));

    }

    @Test
    @DisplayName("일정 참석자 추가")
    void createAttendee() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(member3.getEmail(), CHAT);
        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(post("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(SuccessCode.GENERAL_SUCCESS.getMessage()));


        em.flush();
        em.clear();

        List<TravelAttendee> travelAttendees = travelAttendeeRepository.findAllByTravelSchedule_ScheduleId(schedule1.getScheduleId());
        assertThat(travelAttendees).hasSize(3);

        TravelAttendee createdAttendee = travelAttendees.stream()
                .filter(a -> a.getMember().getMemberId().equals(member3.getMemberId()))
                .findFirst()
                .orElseThrow();

        assertThat(createdAttendee.getMember().getEmail()).isEqualTo(member3.getEmail());
        assertThat(createdAttendee.getRole()).isEqualTo(AttendeeRole.GUEST);
        assertThat(createdAttendee.getPermission()).isEqualTo(CHAT);
        assertThat(createdAttendee.getTravelSchedule().getScheduleId()).isEqualTo(schedule1.getScheduleId());

    }


    @Test
    @DisplayName("일정 참석자 추가 시 일정 참석자 5명 넘어 예외 발생")
    void createAttendee_overFiveAttendees() throws Exception {
        // given
        ProfileImage profileImage4 = profileImageRepository.save(ProfileImageFixture.createProfileImage("test4"));
        Member member4 = memberRepository.save(MemberFixture.createNativeTypeMember("member4@email.com", profileImage4));
        ProfileImage profileImage5 = profileImageRepository.save(ProfileImageFixture.createProfileImage("test5"));
        Member member5 = memberRepository.save(MemberFixture.createNativeTypeMember("member5@email.com", profileImage5));
        ProfileImage profileImage6 = profileImageRepository.save(ProfileImageFixture.createProfileImage("test6"));
        Member member6 = memberRepository.save(MemberFixture.createNativeTypeMember("member6@email.com", profileImage6));

        travelAttendeeRepository.saveAll(List.of(
                TravelAttendeeFixture.createAuthorAttendee(schedule1, member1),
                TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ),
                TravelAttendeeFixture.createGuestAttendee(schedule1, member3, CHAT),
                TravelAttendeeFixture.createGuestAttendee(schedule1, member4, READ),
                TravelAttendeeFixture.createGuestAttendee(schedule1, member5, ALL)
        ));

        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(member6.getEmail(), CHAT);

        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(post("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.OVER_ATTENDEE_NUMBER.getMessage()));
    }


    @Test
    @DisplayName("일정 참석자 추가 시 이미 참석한 회원 추가 시도로 예외 발생")
    void createAttendee_alreadyExistsAttendee() throws Exception {
        // given
        travelAttendeeRepository.saveAll(List.of(
                TravelAttendeeFixture.createAuthorAttendee(schedule1, member1),
                TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ)
        ));

        AttendeeRequest request = TravelAttendeeFixture.createAttendeeRequest(member2.getEmail(), CHAT);

        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(post("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.ALREADY_ATTENDEE.getMessage()));
    }

    @Test
    @DisplayName("일정 참석자 접근 권한 수정")
    void updateAttendeePermission() throws Exception{
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(CHAT);
        SecurityTestUtils.mockAuthentication(member1);

        // when
        mockMvc.perform(patch("/api/schedules/{scheduleId}/attendees/{attendeeId}",
                        schedule1.getScheduleId(), guest.getAttendeeId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(SuccessCode.GENERAL_SUCCESS.getMessage()));

        // then
        em.flush();
        em.clear();

        TravelAttendee updatedAttendee = travelAttendeeRepository.findById(guest.getAttendeeId()).orElseThrow();
        assertThat(updatedAttendee.getMember().getMemberId()).isEqualTo(member2.getMemberId());
        assertThat(updatedAttendee.getPermission()).isEqualTo(CHAT);

    }

    @Test
    @DisplayName("일정 참석자 접근 권한 수정 시 다른 일정의 참석자 요청으로 예외 발생")
    void updateAttendeePermission_forbiddenAccess() throws Exception{
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee otherGuest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member3, READ));

        AttendeePermissionRequest request = TravelAttendeeFixture.createAttendeePermissionRequest(CHAT);
        SecurityTestUtils.mockAuthentication(member3);

        // when, then
        mockMvc.perform(patch("/api/schedules/{scheduleId}/attendees/{attendeeId}",
                        schedule1.getScheduleId(), otherGuest.getAttendeeId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE.getMessage()));
    }

    @Test
    @DisplayName("일정 나가기")
    void leaveAttendee() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        SecurityTestUtils.mockAuthentication(member2);

        // when
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId()))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(SuccessCode.GENERAL_SUCCESS.getMessage()));

        // then
        em.flush();
        em.clear();

        Optional<TravelAttendee> leavedAttendee = travelAttendeeRepository.findById(guest.getAttendeeId());
        assertThat(leavedAttendee).isEmpty();
    }


    @Test
    @DisplayName("일정 나가기 요청 시 일정에 접근 권한이 없어 예외 발생")
    void leaveAttendee_forbiddenSchedule() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        SecurityTestUtils.mockAuthentication(member3);

        // when, then
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId()))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_ACCESS_SCHEDULE.getMessage()));
    }

    @Test
    @DisplayName("일정 나가기 요청 시 요청자가 작성자로 예외 발생")
    void leaveAttendee_leaveAuthor() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));

        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees", schedule1.getScheduleId()))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_LEAVE_AUTHOR.getMessage()));
    }


    @Test
    @DisplayName("일정 내보내기")
    void removeAttendee() throws Exception{
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        SecurityTestUtils.mockAuthentication(member1);

        // when
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees/{attendeeId}",
                        schedule1.getScheduleId(), guest.getAttendeeId()))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(SuccessCode.GENERAL_SUCCESS.getMessage()));

        // then
        em.flush();
        em.clear();

        Optional<TravelAttendee> removedAttendee = travelAttendeeRepository.findById(guest.getAttendeeId());
        assertThat(removedAttendee).isEmpty();
    }



    @Test
    @DisplayName("일정 내보내기 시 요청자가 작성자가 아니여서 예외 발생")
    void removeAttendee_notAuthor() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        SecurityTestUtils.mockAuthentication(member2);

        // when, then
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees/{attendeeId}",
                        schedule1.getScheduleId(), guest.getAttendeeId()))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN_REMOVE_ATTENDEE.getMessage()));
    }

    @Test
    @DisplayName("일정 내보내기 시 다른 일정의 참석자로 예외 발생")
    void removeAttendee_anotherScheduleAttendee() throws Exception {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee guest = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member2, READ));

        SecurityTestUtils.mockAuthentication(member1);

        // when, then
        mockMvc.perform(delete("/api/schedules/{scheduleId}/attendees/{attendeeId}",
                        schedule1.getScheduleId(), guest.getAttendeeId()))
                .andDo(print())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.ATTENDEE_NOT_FOUND.getMessage()));
    }




}
