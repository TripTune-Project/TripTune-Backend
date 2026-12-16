package com.triptune.attendee.repository;

import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.attendee.fixture.TravelAttendeeFixture;
import com.triptune.global.config.QuerydslConfig;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.repository.MemberRepository;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.repository.ProfileImageRepository;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.schedule.repository.TravelScheduleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static com.triptune.attendee.enums.AttendeePermission.*;
import static com.triptune.attendee.enums.AttendeeRole.AUTHOR;
import static com.triptune.attendee.enums.AttendeeRole.GUEST;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({QuerydslConfig.class})
@ActiveProfiles("h2")
public class TravelAttendeeRepositoryTest {
    @Autowired private TravelScheduleRepository travelScheduleRepository;
    @Autowired private TravelAttendeeRepository travelAttendeeRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private ProfileImageRepository profileImageRepository;
    @Autowired private EntityManager em;

    private TravelSchedule schedule1;
    private TravelSchedule schedule2;
    private TravelSchedule schedule3;
    private Member member1;
    private Member member2;



    @BeforeEach
    void setUp(){
        ProfileImage profileImage1 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member1Image"));
        member1 = memberRepository.save(MemberFixture.createNativeTypeMember("member1@email.com", profileImage1));

        ProfileImage profileImage2 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member2Image"));
        member2 = memberRepository.save(MemberFixture.createNativeTypeMember("member2@email.com", profileImage2));

        schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트1"));
        schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트2"));
        schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트3"));
    }

    @Test
    @DisplayName("참석자 생성")
    void createTravelAttendee() {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member1, READ));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        TravelAttendee guest = TravelAttendeeFixture.createGuestAttendee(schedule1, member1, ALL);

        // when
        travelAttendeeRepository.save(guest);

        // then
        assertThat(guest.getAttendeeId()).isNotNull();
        assertThat(guest.getCreatedAt()).isEqualTo(guest.getUpdatedAt());
    }


    @Test
    @DisplayName("일정 참가자인지 확인 true 반환")
    void existsAttendee_true(){
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member1, READ));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        // when
        boolean response = travelAttendeeRepository.existsAttendee(schedule1.getScheduleId(), member1.getMemberId(), AUTHOR);

        // then
        assertThat(response).isTrue();
    }

    @Test
    @DisplayName("일정 참가자인지 확인 false 반환")
    void existsAttendee_false(){
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member1, READ));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        // when
        boolean response = travelAttendeeRepository.existsAttendee(schedule1.getScheduleId(), member2.getMemberId(), GUEST);

        // then
        assertThat(response).isFalse();
    }

    @Test
    @DisplayName("일정 작성자 닉네임 조회")
    void findAuthorNicknameByScheduleId(){
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member1, READ));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        // when
        String response = travelAttendeeRepository.findAuthorNicknameByScheduleId(schedule1.getScheduleId());

        // then
        assertThat(response).isEqualTo(member1.getNickname());
    }

    @Test
    @DisplayName("일정 id 기준으로 참석자들 조회")
    void findAllByScheduleId(){
        // given
        TravelAttendee attendee1 = travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee attendee2 = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        // when
        List<TravelAttendee> response = travelAttendeeRepository.findAllByScheduleId(schedule1.getScheduleId());

        // then
        assertThat(response.get(0).getTravelSchedule().getScheduleId()).isEqualTo(schedule1.getScheduleId());
        assertThat(response.get(0).getAttendeeId()).isEqualTo(attendee1.getAttendeeId());
        assertThat(response.get(1).getTravelSchedule().getScheduleId()).isEqualTo(schedule1.getScheduleId());
        assertThat(response.get(1).getAttendeeId()).isEqualTo(attendee2.getAttendeeId());
    }

    @Test
    @DisplayName("사용자 id 기준으로 참석자들 조회")
    void findAllByMemberId(){
        // given
        TravelAttendee attendee1 = travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        TravelAttendee attendee2 = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member1, READ));

        // when
        List<TravelAttendee> response = travelAttendeeRepository.findAllByMemberId(member1.getMemberId());

        // then
        assertThat(response.get(0).getMember().getMemberId()).isEqualTo(member1.getMemberId());
        assertThat(response.get(0).getAttendeeId()).isEqualTo(attendee1.getAttendeeId());
        assertThat(response.get(1).getMember().getMemberId()).isEqualTo(member1.getMemberId());
        assertThat(response.get(1).getAttendeeId()).isEqualTo(attendee2.getAttendeeId());
    }


    @Test
    @DisplayName("일정에 참석자 모두 삭제")
    void deleteAllByScheduleId() {
        // given
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule1, member2, READ));

        TravelAttendee otherAttendee = travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule2, member1));

        // when
        travelAttendeeRepository.deleteAllByScheduleId(schedule1.getScheduleId());

        // then
        em.flush();
        em.clear();

        List<TravelAttendee> deletedAttendees = travelAttendeeRepository.findAllByScheduleId(schedule1.getScheduleId());
        assertThat(deletedAttendees).isEmpty();

        List<TravelAttendee> schedule2Attendees = travelAttendeeRepository.findAllByScheduleId(schedule2.getScheduleId());
        assertThat(schedule2Attendees).hasSize(1);
        assertThat(schedule2Attendees.get(0).getAttendeeId()).isEqualTo(otherAttendee.getAttendeeId());
    }

    @Test
    @DisplayName("작성자 정보(id,권한)을 이용해 scheduleId 리스트 조회")
    void findScheduleIdsByMemberIdAndRole() {
        // given
        TravelSchedule schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));

        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule2, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member2, CHAT));

        TravelSchedule schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        // when
        List<Long> response = travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(member1.getMemberId(), AUTHOR);

        // then
        // then
        assertThat(response)
                .hasSize(2)
                .containsExactlyInAnyOrder(
                        schedule1.getScheduleId(),
                        schedule2.getScheduleId()
                );
    }


    @Test
    @DisplayName("memberId 이용해 참석자 정보 삭제")
    void deleteAllByMemberId() {
        // given
        TravelSchedule schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));

        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule2, member1));
        TravelAttendee attendee1 = travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member2, CHAT));

        TravelSchedule schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        TravelAttendee attendee2 = travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        // when
        travelAttendeeRepository.deleteAllByMemberId(member1.getMemberId());

        // then
        em.flush();
        em.clear();

        List<TravelAttendee> result1 = travelAttendeeRepository.findAllByScheduleId(schedule1.getScheduleId());
        assertThat(result1).isEmpty();
        List<TravelAttendee> result2 = travelAttendeeRepository.findAllByScheduleId(schedule2.getScheduleId());
        assertThat(result2).hasSize(1);
        assertThat(result2.get(0).getAttendeeId()).isEqualTo(attendee1.getAttendeeId());
        List<TravelAttendee> result3 = travelAttendeeRepository.findAllByScheduleId(schedule3.getScheduleId());
        assertThat(result3).hasSize(1);
        assertThat(result3.get(0).getAttendeeId()).isEqualTo(attendee2.getAttendeeId());


    }


    @Test
    @DisplayName("scheduleIds 이용해 참석자 정보 삭제")
    void deleteAllByScheduleIdIn() {
        // given
        TravelSchedule schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule1, member1));

        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule2, member1));
        travelAttendeeRepository.save(TravelAttendeeFixture.createGuestAttendee(schedule2, member2, CHAT));

        TravelSchedule schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelAttendeeRepository.save(TravelAttendeeFixture.createAuthorAttendee(schedule3, member2));

        List<Long> scheduleIds = List.of(schedule1.getScheduleId(), schedule2.getScheduleId(), schedule3.getScheduleId());

        // when
        travelAttendeeRepository.deleteAllByScheduleIdIn(scheduleIds);

        // then
        em.flush();
        em.clear();

        List<TravelAttendee> result1 = travelAttendeeRepository.findAllByScheduleId(schedule1.getScheduleId());
        assertThat(result1).isEmpty();
        List<TravelAttendee> result2 = travelAttendeeRepository.findAllByScheduleId(schedule2.getScheduleId());
        assertThat(result2).isEmpty();
        List<TravelAttendee> result3 = travelAttendeeRepository.findAllByScheduleId(schedule3.getScheduleId());
        assertThat(result3).isEmpty();


    }


}
