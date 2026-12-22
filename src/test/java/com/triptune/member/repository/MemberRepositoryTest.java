package com.triptune.member.repository;

import com.triptune.global.config.QuerydslConfig;
import com.triptune.member.entity.Member;
import com.triptune.member.entity.SocialMember;
import com.triptune.member.enums.JoinType;
import com.triptune.member.enums.SocialType;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.fixture.SocialMemberFixture;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.repository.ProfileImageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({QuerydslConfig.class})
@ActiveProfiles("h2")
class MemberRepositoryTest  {

    @Autowired private MemberRepository memberRepository;
    @Autowired private ProfileImageRepository profileImageRepository;
    @Autowired private SocialMemberRepository socialMemberRepository;


    @Test
    @DisplayName("사용자 생성")
    void createMember() {
        // given
        ProfileImage profileImage = ProfileImageFixture.createProfileImage("memberImage");
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        // when
        memberRepository.save(member);

        // then
        assertThat(member.getMemberId()).isNotNull();
        assertThat(member.getCreatedAt()).isEqualTo(member.getUpdatedAt());
    }


    @Test
    @DisplayName("채팅 회원들 프로필 조회")
    void findMembersProfileByMemberId() {
        // given
        ProfileImage profileImage1 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member1Image"));
        Member member1 = memberRepository.save(MemberFixture.createNativeTypeMember("member1@email.com", profileImage1));

        ProfileImage profileImage2 = profileImageRepository.save(ProfileImageFixture.createProfileImage("member2Image"));
        Member member2 = memberRepository.save(MemberFixture.createNativeTypeMember("member2@email.com", profileImage2));

        Set<Long> request = new HashSet<>();
        request.add(member1.getMemberId());
        request.add(member1.getMemberId());
        request.add(member2.getMemberId());

        // when
        List<Member> response = memberRepository.findByIdsWithProfileImage(request);

        // then
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.get(0).getMemberId()).isEqualTo(member1.getMemberId());
        assertThat(response.get(0).getNickname()).isEqualTo(member1.getNickname());
        assertThat(response.get(1).getMemberId()).isEqualTo(member2.getMemberId());
        assertThat(response.get(1).getNickname()).isEqualTo(member2.getNickname());
    }

    @Test
    @DisplayName("회원의 일반 정보와 소셜 정보 조회 - 소셜 회원")
    void findByIdWithSocialMembersAndProfileImage_social() {
        // given
        ProfileImage profileImage = profileImageRepository.save(ProfileImageFixture.createProfileImage("memberImage"));
        Member member = memberRepository.save(MemberFixture.createSocialTypeMember("member1@email.com", profileImage));

        SocialMember socialMember1 = socialMemberRepository.save(SocialMemberFixture.createSocialMember(member, SocialType.KAKAO, "kakao"));
        SocialMember socialMember2 = socialMemberRepository.save(SocialMemberFixture.createSocialMember(member, SocialType.NAVER, "naver"));

        // when
        Member response = memberRepository.findByIdWithSocialMembersAndProfileImage(member.getMemberId()).get();

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getJoinType()).isEqualTo(JoinType.SOCIAL);
        assertThat(response.getSocialMembers().size()).isEqualTo(2);
        assertThat(response.getSocialMembers().get(0).getSocialId()).isEqualTo(socialMember1.getSocialId());
        assertThat(response.getSocialMembers().get(1).getSocialType()).isEqualTo(SocialType.NAVER);
        assertThat(response.getProfileImage().getS3ObjectKey()).isEqualTo(profileImage.getS3ObjectKey());
    }

    @Test
    @DisplayName("회원의 일반 정보와 소셜 정보 조회 - 일반 회원")
    void findByIdWithSocialMembersAndProfileImage_native() {
        // given
        ProfileImage profileImage = profileImageRepository.save(ProfileImageFixture.createProfileImage("memberImage"));
        Member member = memberRepository.save(MemberFixture.createNativeTypeMember("member@email.com", profileImage));

        // when
        Member response = memberRepository.findByIdWithSocialMembersAndProfileImage(member.getMemberId()).get();

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(response.getSocialMembers().size()).isEqualTo(0);
        assertThat(response.getProfileImage().getS3ObjectKey()).isEqualTo(profileImage.getS3ObjectKey());
    }


    @Test
    @DisplayName("회원의 일반 정보와 소셜 정보 조회 - 통합 회원")
    void findByIdWithSocialMembersAndProfileImage_both() {
        // given
        ProfileImage profileImage = profileImageRepository.save(ProfileImageFixture.createProfileImage("memberImage"));
        Member member = memberRepository.save(MemberFixture.createBothTypeMember("member@email.com", profileImage));

        SocialMember socialMember1 = socialMemberRepository.save(SocialMemberFixture.createSocialMember(member, SocialType.KAKAO, "kakao"));
        SocialMember socialMember2 = socialMemberRepository.save(SocialMemberFixture.createSocialMember(member, SocialType.NAVER, "naver"));

        // when
        Member response = memberRepository.findByIdWithSocialMembersAndProfileImage(member.getMemberId()).get();

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getJoinType()).isEqualTo(JoinType.BOTH);
        assertThat(response.getSocialMembers().size()).isEqualTo(2);
        assertThat(response.getSocialMembers().get(0).getSocialId()).isEqualTo(socialMember1.getSocialId());
        assertThat(response.getSocialMembers().get(1).getSocialType()).isEqualTo(SocialType.NAVER);
        assertThat(response.getProfileImage().getS3ObjectKey()).isEqualTo(profileImage.getS3ObjectKey());
    }


}

