package com.triptune.member.service;

import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.attendee.fixture.TravelAttendeeFixture;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.bookmark.fixture.BookmarkFixture;
import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.bookmark.repository.dto.PlaceBookmarkQueryDto;
import com.triptune.chat.event.ChatDeleteEvent;
import com.triptune.chat.repository.ChatMessageRepository;
import com.triptune.common.entity.ContentType;
import com.triptune.common.entity.City;
import com.triptune.common.entity.Country;
import com.triptune.common.entity.District;
import com.triptune.common.fixture.*;
import com.triptune.email.dto.request.EmailRequest;
import com.triptune.email.exception.EmailVerifyException;
import com.triptune.email.service.EmailService;
import com.triptune.global.exception.DataExistException;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.redis.RedisService;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.security.jwt.JwtUtils;
import com.triptune.global.security.jwt.exception.CustomJwtUnAuthorizedException;
import com.triptune.global.util.PageUtils;
import com.triptune.member.dto.request.*;
import com.triptune.member.dto.response.MemberInfoResponse;
import com.triptune.member.dto.response.RefreshTokenResponse;
import com.triptune.member.entity.Member;
import com.triptune.member.enums.DeactivateValue;
import com.triptune.member.enums.JoinType;
import com.triptune.member.enums.SocialType;
import com.triptune.member.exception.FailLoginException;
import com.triptune.member.exception.IncorrectPasswordException;
import com.triptune.member.exception.InvalidPasswordResetTokenException;
import com.triptune.member.exception.UnsupportedSocialMemberException;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.fixture.SocialMemberFixture;
import com.triptune.member.repository.MemberRepository;
import com.triptune.member.service.dto.LoginResult;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.service.ProfileImageService;
import com.triptune.route.repository.TravelRouteRepository;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.schedule.repository.TravelScheduleRepository;
import com.triptune.travel.dto.response.PlaceBookmarkResponse;
import com.triptune.travel.entity.TravelImage;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.ThemeType;
import com.triptune.travel.fixture.TravelImageFixture;
import com.triptune.travel.fixture.TravelPlaceFixture;
import jakarta.mail.MessagingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.triptune.attendee.enums.AttendeePermission.*;
import static com.triptune.attendee.enums.AttendeeRole.AUTHOR;
import static com.triptune.bookmark.enums.BookmarkSortType.NAME;
import static com.triptune.bookmark.enums.BookmarkSortType.NEWEST;
import static com.triptune.global.redis.enums.RedisKeyType.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MemberServiceTest {
    private final String ACCESS_TOKEN = "MemberAccessToken";
    private final String REFRESH_TOKEN = "MemberRefreshToken";
    private final String PASSWORD_TOKEN = "MemberPasswordToken";

    @InjectMocks private MemberService memberService;
    @Mock private MemberRepository memberRepository;
    @Mock private JwtUtils jwtUtils;
    @Mock private RedisService redisService;
    @Mock private EmailService emailService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private ProfileImageService profileImageService;
    @Mock private TravelAttendeeRepository travelAttendeeRepository;
    @Mock private TravelRouteRepository travelRouteRepository;
    @Mock private ChatMessageRepository chatMessageRepository;
    @Mock private TravelScheduleRepository travelScheduleRepository;
    @Mock private BookmarkRepository bookmarkRepository;
    @Mock private S3ObjectManager s3ObjectManager;
    @Mock private ApplicationEventPublisher publisher;

    private ProfileImage profileImage;

    private TravelPlace place1WithThumb;
    private TravelPlace place2WithThumb;
    private TravelPlace place3WithoutThumb;

    private TravelImage place1Thumb;
    private TravelImage place2Thumb;

    private String place1ThumbUrl;
    private String place2ThumbUrl;


    @BeforeEach
    void setUp() {
        Country country = CountryFixture.createCountry();
        City city = CityFixture.createSeoul(country);
        District district = DistrictFixture.createDistrict(city, "강남구");
        ContentType contentType = ContentTypeFixture.createContentType(ThemeType.ATTRACTIONS);

        profileImage = ProfileImageFixture.createProfileImage("memberImage");

        place1WithThumb = TravelPlaceFixture.createTravelPlace(country, city, district, contentType, "가장소");
        place1Thumb = TravelImageFixture.createTravelImage(place1WithThumb, "test", true);
        TravelImageFixture.createTravelImage(place1WithThumb, "test2", false);
        place1ThumbUrl = S3Fixture.createS3ObjectUrl(place1Thumb.getS3ObjectKey());

        place2WithThumb = TravelPlaceFixture.createTravelPlace(country, city, district, contentType, "나장소");
        place2Thumb = TravelImageFixture.createTravelImage(place2WithThumb, "test", true);
        place2ThumbUrl = S3Fixture.createS3ObjectUrl(place2Thumb.getS3ObjectKey());

        place3WithoutThumb = TravelPlaceFixture.createTravelPlace(country, city, district, contentType, "다장소");
        TravelImageFixture.createTravelImage(place3WithoutThumb, "test", true);
    }


    @Test
    @DisplayName("회원가입")
    void join(){
        // given
        JoinRequest request = MemberFixture.createMemberRequest(
                "member@email.com",
                "password12!@",
                "password12!@",
                "nickname"
        );

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(EMAIL_VERIFIED_VALUE);
        when(profileImageService.saveDefaultProfileImage())
                .thenReturn(ProfileImageFixture.createProfileImage("test.jpg"));

        // when
        assertDoesNotThrow(() -> memberService.join(request));

        // then
        verify(memberRepository).save(any(Member.class));
        verify(redisService).deleteData(EMAIL_VERIFIED, request.getEmail());
    }


    @Test
    @DisplayName("회원가입 시 이미 가입한 이메일이 존재해 예외 발생")
    void join_duplicatedEmail(){
        // given
        JoinRequest request = MemberFixture.createMemberRequest(
                "member@email.com",
                "password12!@",
                "password12!@",
                "nickname"
        );

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(true);

        // when
        DataExistException fail = assertThrows(DataExistException.class,
                () -> memberService.join(request));

        // then
        verify(memberRepository, times(0)).save(any(Member.class));
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_EXISTED_EMAIL);
    }

    @Test
    @DisplayName("회원가입 시 이미 가입한 닉네임이 존재해 예외 발생")
    void join_duplicatedNickname(){
        // given
        JoinRequest request = MemberFixture.createMemberRequest(
                "member@email.com",
                "password12!@",
                "password12!@",
                "nickname"
        );

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(true);

        // when
        DataExistException fail = assertThrows(DataExistException.class,
                () -> memberService.join(request));

        // then
        verify(memberRepository, times(0)).save(any());
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_EXISTED_NICKNAME);
    }


    @Test
    @DisplayName("회원가입 시 인증된 이메일이 아니여서 예외 발생1")
    void join_notVerifiedEmail1(){
        // given
        JoinRequest request = MemberFixture.createMemberRequest(
                "member@email.com",
                "password12!@",
                "password12!@",
                "nickname"
        );

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(null);

        // when
        EmailVerifyException fail = assertThrows(EmailVerifyException.class,
                () -> memberService.join(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.NOT_VERIFIED_EMAIL);
    }

    @Test
    @DisplayName("회원가입 시 인증된 이메일이 아니여서 예외 발생2")
    void join_notVerifiedEmail2(){
        // given
        JoinRequest request = MemberFixture.createMemberRequest(
                "member@email.com",
                "password12!@",
                "password12!@",
                "nickname"
        );

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn("false");

        // when
        EmailVerifyException fail = assertThrows(EmailVerifyException.class,
                () -> memberService.join(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.NOT_VERIFIED_EMAIL);
    }

    @Test
    @DisplayName("일반 회원 로그인")
    void login_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        LoginRequest request = MemberFixture.createLoginRequest(member.getEmail(), member.getPassword());

        when(memberRepository.findByEmail(member.getEmail()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(jwtUtils.createAccessToken(member.getMemberId()))
                .thenReturn(ACCESS_TOKEN);
        when(jwtUtils.createRefreshToken(member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);

        // when
        LoginResult response = memberService.login(request);

        // then
        verify(redisService).save(eq(LOGIN), eq(member.getMemberId()), eq(REFRESH_TOKEN), anyLong());
        assertThat(response.nickname()).isEqualTo(member.getNickname());
        assertThat(response.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(response.refreshToken()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    @DisplayName("통합 회원 로그인")
    void login_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        LoginRequest request = MemberFixture.createLoginRequest(member.getEmail(), member.getPassword());

        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(jwtUtils.createAccessToken(member.getMemberId()))
                .thenReturn(ACCESS_TOKEN);
        when(jwtUtils.createRefreshToken(member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);

        // when
        LoginResult response = memberService.login(request);

        // then
        verify(redisService).save(eq(LOGIN), eq(member.getMemberId()), eq(REFRESH_TOKEN), anyLong());
        assertThat(response.nickname()).isEqualTo(member.getNickname());
        assertThat(response.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(response.refreshToken()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    @DisplayName("로그인 시 회원 데이터 없어 예외 발생")
    void login_memberNotFound(){
        // given
        LoginRequest request = MemberFixture.createLoginRequest("notMember@email.com", PASSWORD_TOKEN);

        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        // when
        FailLoginException fail = assertThrows(FailLoginException.class,
                () -> memberService.login(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FAILED_LOGIN);
    }

    @Test
    @DisplayName("로그인 시 비밀번호 맞지 않아 예외 발생")
    void login_mismatchPassword(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        LoginRequest request = MemberFixture.createLoginRequest(member.getEmail(), "notEqualPassword");

        when(memberRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(request.getPassword(), member.getPassword()))
                .thenReturn(false);

        // when
        FailLoginException fail = assertThrows(FailLoginException.class,
                () -> memberService.login(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.FAILED_LOGIN);
    }

    @Test
    @DisplayName("일반 회원 로그아웃")
    void logout_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        LogoutRequest request = MemberFixture.createLogoutRequest(member.getNickname());

        when(memberRepository.findByNickname(member.getNickname()))
                .thenReturn(Optional.of(member));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        memberService.logout(request, ACCESS_TOKEN);

        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
    }


    @Test
    @DisplayName("소셜 회원 로그아웃")
    void logout_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMemberWithId(1L, "member@email.com", profileImage);

        LogoutRequest request = MemberFixture.createLogoutRequest(member.getNickname());

        when(memberRepository.findByNickname(member.getNickname()))
                .thenReturn(Optional.of(member));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        memberService.logout(request, ACCESS_TOKEN);

        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
    }

    @Test
    @DisplayName("통합 회원 로그아웃")
    void logout_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        LogoutRequest request = MemberFixture.createLogoutRequest(member.getNickname());

        when(memberRepository.findByNickname(member.getNickname()))
                .thenReturn(Optional.of(member));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        memberService.logout(request, ACCESS_TOKEN);

        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
    }


    @Test
    @DisplayName("일반 회원 로그아웃 시 ttl 지나 블랙리스트 등록 안할 경우")
    void logout_noRemainingTtl(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        LogoutRequest request = MemberFixture.createLogoutRequest(member.getNickname());

        when(memberRepository.findByNickname(member.getNickname()))
                .thenReturn(Optional.of(member));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(-1L);

        // when
        memberService.logout(request, ACCESS_TOKEN);

        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService, never()).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
    }

    @Test
    @DisplayName("로그아웃 요청 시 회원 데이터 없어 예외 발생")
    void logout_memberNotFound(){
        // given
        LogoutRequest request = MemberFixture.createLogoutRequest("notMember");

        when(memberRepository.findByNickname(anyString()))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.logout(request, ACCESS_TOKEN));


        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);

    }

    @Test
    @DisplayName("일반 회원 refresh token 갱신")
    void refreshToken_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        when(jwtUtils.getMemberIdByToken(REFRESH_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(LOGIN, member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);
        when(jwtUtils.createAccessToken(member.getMemberId()))
                .thenReturn(ACCESS_TOKEN);

        // when
        RefreshTokenResponse response = memberService.refreshToken(REFRESH_TOKEN);

        // then
        assertThat(response.getAccessToken()).isNotNull();
    }

    @Test
    @DisplayName("소셜 회원 refresh token 갱신")
    void refreshToken_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMemberWithId(1L, "member@email.com", profileImage);

        when(jwtUtils.getMemberIdByToken(REFRESH_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(LOGIN, member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);
        when(jwtUtils.createAccessToken(member.getMemberId()))
                .thenReturn(ACCESS_TOKEN);

        // when
        RefreshTokenResponse response = memberService.refreshToken(REFRESH_TOKEN);

        // then
        assertThat(response.getAccessToken()).isNotNull();
    }

    @Test
    @DisplayName("통합 회원 refresh token 갱신")
    void refreshToken_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        when(jwtUtils.getMemberIdByToken(REFRESH_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(LOGIN, member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);
        when(jwtUtils.createAccessToken(member.getMemberId()))
                .thenReturn(ACCESS_TOKEN);

        // when
        RefreshTokenResponse response = memberService.refreshToken(REFRESH_TOKEN);

        // then
        assertThat(response.getAccessToken()).isNotNull();
    }


    @Test
    @DisplayName("토큰 갱신 시 redis에 조회 결과 없어 예외 발생")
    void refreshToken_emptyRedis() {
        // given
        String notEqualRefreshToken = "NotEqualRefreshToken";

        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        when(jwtUtils.getMemberIdByToken(notEqualRefreshToken))
                .thenReturn(member.getMemberId());
        when(redisService.getData(LOGIN, member.getMemberId()))
                .thenReturn(null);

        // when
        CustomJwtUnAuthorizedException fail = assertThrows(CustomJwtUnAuthorizedException.class,
                () -> memberService.refreshToken(notEqualRefreshToken));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MISMATCH_REFRESH_TOKEN);
    }


    @Test
    @DisplayName("토큰 갱신 시 저장된 refresh token 과 요청 refresh token 이 불일치해 예외 발생")
    void refreshToken_misMatchRefreshToken() {
        // given
        String notEqualRefreshToken = "NotEqualRefreshToken";

        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        when(jwtUtils.getMemberIdByToken(notEqualRefreshToken))
                .thenReturn(member.getMemberId());
        when(redisService.getData(LOGIN, member.getMemberId()))
                .thenReturn(REFRESH_TOKEN);

        // when
        CustomJwtUnAuthorizedException fail = assertThrows(CustomJwtUnAuthorizedException.class,
                () -> memberService.refreshToken(notEqualRefreshToken));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MISMATCH_REFRESH_TOKEN);
    }

    @Test
    @DisplayName("비밀번호 찾기 성공")
    void findPassword() throws MessagingException {
        // given
        FindPasswordRequest request = MemberFixture.createFindPasswordRequest("member@email.com");

        when(memberRepository.findMemberIdByEmail(request.getEmail()))
                .thenReturn(Optional.of(1L));

        // when
        assertDoesNotThrow(() -> memberService.findPassword(request));

        // then
        verify(emailService).sendResetPasswordEmail(1L, request.getEmail());
    }

    @Test
    @DisplayName("비밀번호 찾기 시 회원 정보 존재하지 않아 예외 발생")
    void findPassword_memberNotFound() throws MessagingException {
        // given
        FindPasswordRequest request = MemberFixture.createFindPasswordRequest("fail@email.com");

        when(memberRepository.findMemberIdByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class, () -> memberService.findPassword(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
        verify(emailService, times(0)).sendResetPasswordEmail(any(), any());
    }


    @Test
    @DisplayName("일반 회원 비밀번호 초기화")
    void resetPassword_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn(PASSWORD_TOKEN);
        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.encode(anyString()))
                .thenReturn(request.getPassword());

        // when
        memberService.resetPassword(request);

        // then
        assertThat(member.getPassword()).isEqualTo(request.getPassword());
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        verify(redisService).deleteData(RESET_PASSWORD, member.getMemberId());
        verify(redisService).deleteData(LOGIN, member.getMemberId());
    }

    @Test
    @DisplayName("소셜 회원 비밀번호 초기화")
    void resetPassword_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn(PASSWORD_TOKEN);
        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.encode(anyString()))
                .thenReturn(request.getPassword());

        // when
        memberService.resetPassword(request);

        // then
        assertThat(member.getPassword()).isEqualTo(request.getPassword());
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);
        verify(redisService).deleteData(RESET_PASSWORD, member.getMemberId());
        verify(redisService).deleteData(LOGIN, member.getMemberId());
    }

    @Test
    @DisplayName("통합 회원 비밀번호 초기화")
    void resetPassword_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn(PASSWORD_TOKEN);
        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.encode(anyString()))
                .thenReturn(request.getPassword());

        // when
        memberService.resetPassword(request);

        // then
        assertThat(member.getPassword()).isEqualTo(request.getPassword());
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);
        verify(redisService).deleteData(RESET_PASSWORD, member.getMemberId());
        verify(redisService).deleteData(LOGIN, member.getMemberId());

    }


    @Test
    @DisplayName("비밀번호 초기화 시 비밀번호 토큰 유효 시간이 만료되어 예외 발생")
    void resetPassword_expiredResetPasswordToken(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn(null);

        // when
        InvalidPasswordResetTokenException fail = assertThrows(InvalidPasswordResetTokenException.class,
                () -> memberService.resetPassword(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_CHANGE_PASSWORD_TOKEN);
    }


    @Test
    @DisplayName("비밀번호 초기화 시 redis 에 조회 결과 없어 예외 발생")
    void resetPassword_emptyRedisData(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn(null);

        // when
        InvalidPasswordResetTokenException fail = assertThrows(InvalidPasswordResetTokenException.class,
                () -> memberService.resetPassword(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_CHANGE_PASSWORD_TOKEN);
    }

    @Test
    @DisplayName("비밀번호 초기화 시 비밀번호 토큰 값이 달라 예외 발생")
    void resetPassword_notMatchPasswordToken(){
        // given
        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(member.getMemberId());
        when(redisService.getData(RESET_PASSWORD, member.getMemberId()))
                .thenReturn("notMatchPasswordToken");

        // when
        InvalidPasswordResetTokenException fail = assertThrows(InvalidPasswordResetTokenException.class,
                () -> memberService.resetPassword(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_CHANGE_PASSWORD_TOKEN);
    }

    @Test
    @DisplayName("비밀번호 초기화 시 회원 정보를 찾을 수 없어 예외 발생")
    void resetPassword_memberNotFound(){
        // given
        ResetPasswordRequest request = MemberFixture.createResetPasswordRequest(
                PASSWORD_TOKEN,
                "password12!@",
                "password12!@"
        );

        when(jwtUtils.getMemberIdByToken(PASSWORD_TOKEN))
                .thenReturn(1004L);
        when(redisService.getData(RESET_PASSWORD, 1004L))
                .thenReturn(PASSWORD_TOKEN);
        when(memberRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.resetPassword(request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }


    @Test
    @DisplayName("일반 회원 비밀번호 변경")
    void changePassword_nativeMember(){
        // given
        String encodedNewPassword = "encodedNewPassword";

        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        ChangePasswordRequest request = MemberFixture.createChangePasswordRequest(
                member.getPassword(),
                "test123!",
                "test123!"
        );

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(request.getNowPassword(), member.getPassword()))
                .thenReturn(true);
        when(passwordEncoder.encode(anyString()))
                .thenReturn(encodedNewPassword);

        // when, then
        assertDoesNotThrow(() -> memberService.changePassword(1L, request));

        assertThat(member.getPassword()).isEqualTo(encodedNewPassword);
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);

    }


    @Test
    @DisplayName("통합 회원 비밀번호 변경")
    void changePassword_bothMember(){
        // given
        String encodedNewPassword = "encodedNewPassword";

        Member member = MemberFixture.createBothTypeMember("member@email.com", profileImage);

        ChangePasswordRequest request = MemberFixture.createChangePasswordRequest(
                member.getPassword(),
                "test123!",
                "test123!"
        );

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(request.getNowPassword(), member.getPassword()))
                .thenReturn(true);
        when(passwordEncoder.encode(request.getNewPassword()))
                .thenReturn(encodedNewPassword);

        // when, then
        assertDoesNotThrow(() -> memberService.changePassword(1L, request));

        assertThat(member.getPassword()).isEqualTo(encodedNewPassword);
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);

    }


    @Test
    @DisplayName("비밀번호 변경 시 회원 정보 찾을 수 없어 예외 발생")
    void changePassword_memberNotFound(){
        // given
        ChangePasswordRequest request = MemberFixture.createChangePasswordRequest(
                "test123@",
                "test123!",
                "test123!"
        );

        when(memberRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.changePassword(1004L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("비밀번호 변경 시 소셜 회원으로 예외 발생")
    void changePassword_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMember("member@email.com", profileImage);

        ChangePasswordRequest request = MemberFixture.createChangePasswordRequest(
                "test123@",
                "test123!",
                "test123!"
        );

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));

        // when
        UnsupportedSocialMemberException fail = assertThrows(UnsupportedSocialMemberException.class,
                () -> memberService.changePassword(1L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_MEMBER_PASSWORD_CHANGE_NOT_ALLOWED);

    }

    @Test
    @DisplayName("비밀번호 변경 시 저장된 비밀번호와 일치하지 않아 예외 발생")
    void changePassword_incorrectSavedPassword(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        ChangePasswordRequest request = MemberFixture.createChangePasswordRequest(
                "incorrect123@",
                "test123!",
                "test123!"
        );

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(request.getNowPassword(), member.getPassword()))
                .thenReturn(false);

        // when
        IncorrectPasswordException fail = assertThrows(IncorrectPasswordException.class,
                () -> memberService.changePassword(1L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INCORRECT_PASSWORD);
    }

    @Test
    @DisplayName("일반 회원 정보 조회")
    void getMemberInfo_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);
        String profileUrl = S3Fixture.createS3ObjectUrl(profileImage.getS3ObjectKey());

        when(memberRepository.findByIdWithProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(s3ObjectManager.generateS3ObjectUrl(profileImage.getS3ObjectKey()))
                .thenReturn(profileUrl);

        // when
        MemberInfoResponse response = memberService.getMemberInfo(1L);

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getNickname()).isEqualTo(member.getNickname());
        assertThat(response.getProfileImage()).isEqualTo(profileUrl);
    }

    @Test
    @DisplayName("소셜 회원 정보 조회")
    void getMemberInfo_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMember("member@email.com", profileImage);;
        String profileUrl = S3Fixture.createS3ObjectUrl(profileImage.getS3ObjectKey());

        when(memberRepository.findByIdWithProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(s3ObjectManager.generateS3ObjectUrl(profileImage.getS3ObjectKey()))
                .thenReturn(profileUrl);

        // when
        MemberInfoResponse response = memberService.getMemberInfo(1L);

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getNickname()).isEqualTo(member.getNickname());
        assertThat(response.getProfileImage()).isEqualTo(profileUrl);
    }


    @Test
    @DisplayName("통합 회원 정보 조회")
    void getMemberInfo_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMember("member@email.com", profileImage);;
        String profileUrl = S3Fixture.createS3ObjectUrl(profileImage.getS3ObjectKey());

        when(memberRepository.findByIdWithProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(s3ObjectManager.generateS3ObjectUrl(profileImage.getS3ObjectKey()))
                .thenReturn(profileUrl);

        // when
        MemberInfoResponse response = memberService.getMemberInfo(1L);

        // then
        assertThat(response.getEmail()).isEqualTo(member.getEmail());
        assertThat(response.getNickname()).isEqualTo(member.getNickname());
        assertThat(response.getProfileImage()).isEqualTo(profileUrl);
    }

    @Test
    @DisplayName("회원 정보 조회 시 회원 데이터가 없어 예외 발생")
    void getMemberInfo_memberNotFound(){
        // given
        when(memberRepository.findByIdWithProfileImage(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.getMemberInfo(1004L));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("일반 회원 닉네임 변경")
    void changeNickname_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        ChangeNicknameRequest request = MemberFixture.createChangeNicknameRequest("newNickname");

        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));

        // when
        assertDoesNotThrow(() -> memberService.changeNickname(1L, request));

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.getNickname()).isEqualTo(request.getNickname());
    }

    @Test
    @DisplayName("소셜 회원 닉네임 변경")
    void changeNickname_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMember("member@email.com", profileImage);

        ChangeNicknameRequest request = MemberFixture.createChangeNicknameRequest("newNickname");

        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));

        // when
        assertDoesNotThrow(() -> memberService.changeNickname(1L, request));

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.SOCIAL);
        assertThat(member.getNickname()).isEqualTo(request.getNickname());
    }

    @Test
    @DisplayName("통합 회원 닉네임 변경")
    void changeNickname_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMember("member@email.com", profileImage);

        ChangeNicknameRequest request = MemberFixture.createChangeNicknameRequest("newNickname");

        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));

        // when
        assertDoesNotThrow(() -> memberService.changeNickname(1L, request));

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);
        assertThat(member.getNickname()).isEqualTo(request.getNickname());
    }

    @Test
    @DisplayName("회원 닉네임 변경 시 이미 존재하는 닉네임으로 예외 발생")
    void changeNickname_duplicatedNickname(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        ChangeNicknameRequest request = MemberFixture.createChangeNicknameRequest("newNickname");

        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(true);

        // when
        DataExistException fail = assertThrows(DataExistException.class,
                () -> memberService.changeNickname(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_EXISTED_NICKNAME);
    }

    @Test
    @DisplayName("회원 닉네임 변경 시 회원 데이터가 없어 예외 발생")
    void changeNickname_memberNotFound(){
        // given
        ChangeNicknameRequest request = MemberFixture.createChangeNicknameRequest("newNickname");

        when(memberRepository.existsByNickname(request.getNickname()))
                .thenReturn(false);
        when(memberRepository.findById(1000L)).
                thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.changeNickname(1000L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }


    @Test
    @DisplayName("일반 회원 이메일 변경")
    void changeEmail_nativeMember(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(EMAIL_VERIFIED_VALUE);

        // when
        assertDoesNotThrow(() -> memberService.changeEmail(1L, request));

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.getEmail()).isEqualTo(request.getEmail());
        verify(redisService).deleteData(EMAIL_VERIFIED, request.getEmail());
    }

    @Test
    @DisplayName("소셜 회원 이메일 변경")
    void changeEmail_socialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(EMAIL_VERIFIED_VALUE);

        // when
        assertThatCode(() -> memberService.changeEmail(1L, request))
                .doesNotThrowAnyException();

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.SOCIAL);
        assertThat(member.getEmail()).isEqualTo(request.getEmail());
        verify(redisService).deleteData(EMAIL_VERIFIED, request.getEmail());
    }

    @Test
    @DisplayName("통합 회원 이메일 변경")
    void changeEmail_bothMember(){
        // given
        Member member = MemberFixture.createBothTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.findById(1L))
                .thenReturn(Optional.of(member));
        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(EMAIL_VERIFIED_VALUE);

        // when
        assertThatCode(() -> memberService.changeEmail(1L, request))
                .doesNotThrowAnyException();

        // then
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);
        assertThat(member.getEmail()).isEqualTo(request.getEmail());
        verify(redisService).deleteData(EMAIL_VERIFIED, request.getEmail());
    }

    @Test
    @DisplayName("이메일 변경 시 이미 존재하는 이메일로 예외 발생")
    void changeEmail_duplicatedEmail(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(true);

        // when
        DataExistException fail = assertThrows(DataExistException.class,
                () -> memberService.changeEmail(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_EXISTED_EMAIL);

    }

    @Test
    @DisplayName("이메일 변경 시 인증된 이메일이 아니여서 예외 발생1")
    void changeEmail_notVerifiedEmail1(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(null);

        // when
        EmailVerifyException fail = assertThrows(EmailVerifyException.class,
                () -> memberService.changeEmail(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.NOT_VERIFIED_EMAIL);
    }


    @Test
    @DisplayName("이메일 변경 시 인증된 이메일이 아니여서 예외 발생2")
    void changeEmail_notVerifiedEmail2(){
        // given
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn("false");

        // when
        EmailVerifyException fail = assertThrows(EmailVerifyException.class,
                () -> memberService.changeEmail(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.NOT_VERIFIED_EMAIL);
    }


    @Test
    @DisplayName("이메일 변경 시 회원 데이터 존재하지 않아 예외 발생")
    void changeEmail_memberNotFound(){
        // given
        EmailRequest request = MemberFixture.createEmailRequest("changeMember@email.com");

        when(memberRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        when(redisService.getData(eq(EMAIL_VERIFIED), anyString()))
                .thenReturn(EMAIL_VERIFIED_VALUE);
        when(memberRepository.findById(1000L))
                .thenReturn(Optional.empty());


        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.changeEmail(1000L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("북마크로 등록된 여행지 데이터 조회 - 최신순")
    void getMemberBookmarks_sortNewest(){
        // given
        Pageable pageable = PageUtils.bookmarkPageable(1);
        List<PlaceBookmarkQueryDto> travelPlaces = List.of(
                BookmarkFixture.createPlaceBookmarkQueryDto(place1WithThumb, place1Thumb.getS3ObjectKey()),
                BookmarkFixture.createPlaceBookmarkQueryDto(place2WithThumb, place2Thumb.getS3ObjectKey()),
                BookmarkFixture.createPlaceBookmarkQueryDto(place3WithoutThumb, null)
        );
        Page<PlaceBookmarkQueryDto> travelPlacePage = PageUtils.createPage(travelPlaces, pageable, travelPlaces.size());

        when(bookmarkRepository.findSortedMemberBookmarks(eq(1L), any(Pageable.class), eq(NEWEST)))
                .thenReturn(travelPlacePage);
        when(s3ObjectManager.generateS3ObjectUrl(place1Thumb.getS3ObjectKey()))
                .thenReturn(place1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(place2Thumb.getS3ObjectKey()))
                .thenReturn(place2ThumbUrl);

        // when
        Page<PlaceBookmarkResponse> response = memberService.getMemberBookmarks(1, 1L, NEWEST);

        // then

        List<PlaceBookmarkResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(3);
        assertThat(content.get(0).getPlaceName()).isEqualTo(place1WithThumb.getPlaceName());
        assertThat(content.get(0).getThumbnailUrl()).isEqualTo(place1ThumbUrl);
        assertThat(content.get(1).getPlaceName()).isEqualTo(place2WithThumb.getPlaceName());
        assertThat(content.get(1).getThumbnailUrl()).isEqualTo(place2ThumbUrl);
        assertThat(content.get(2).getPlaceName()).isEqualTo(place3WithoutThumb.getPlaceName());
        assertThat(content.get(2).getThumbnailUrl()).isNull();
    }


    @Test
    @DisplayName("북마크로 등록된 여행지 데이터 조회 - 이름순")
    void getMemberBookmarks_sortName(){
        // given
        Pageable pageable = PageUtils.bookmarkPageable(1);
        List<PlaceBookmarkQueryDto> travelPlaces = List.of(
                BookmarkFixture.createPlaceBookmarkQueryDto(place1WithThumb, place1Thumb.getS3ObjectKey()),
                BookmarkFixture.createPlaceBookmarkQueryDto(place2WithThumb, place2Thumb.getS3ObjectKey()),
                BookmarkFixture.createPlaceBookmarkQueryDto(place3WithoutThumb, null)
        );
        Page<PlaceBookmarkQueryDto> travelPlacePage = PageUtils.createPage(travelPlaces, pageable, travelPlaces.size());

        when(bookmarkRepository.findSortedMemberBookmarks(eq(1L), any(Pageable.class), eq(NAME)))
                .thenReturn(travelPlacePage);
        when(s3ObjectManager.generateS3ObjectUrl(place1Thumb.getS3ObjectKey())
        ).thenReturn(place1ThumbUrl);
        when(s3ObjectManager.generateS3ObjectUrl(place2Thumb.getS3ObjectKey()))
                .thenReturn(place2ThumbUrl);

        // when
        Page<PlaceBookmarkResponse> response = memberService.getMemberBookmarks(1, 1L, NAME);

        // then


        List<PlaceBookmarkResponse> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(3);
        assertThat(content.get(0).getPlaceName()).isEqualTo(place1WithThumb.getPlaceName());
        assertThat(content.get(0).getThumbnailUrl()).isEqualTo(place1ThumbUrl);
        assertThat(content.get(1).getPlaceName()).isEqualTo(place2WithThumb.getPlaceName());
        assertThat(content.get(1).getThumbnailUrl()).isEqualTo(place2ThumbUrl);
        assertThat(content.get(2).getPlaceName()).isEqualTo(place3WithoutThumb.getPlaceName());
        assertThat(content.get(2).getThumbnailUrl()).isNull();
    }

    @Test
    @DisplayName("북마크로 등록된 여행지 데이터 조회 시 데이터 없는 경우")
    void getMemberBookmarks_emptyData(){
        // given
        Pageable pageable = PageUtils.bookmarkPageable(1);
        Page<PlaceBookmarkQueryDto> travelPlacePage = PageUtils.createPage(Collections.emptyList(), pageable, 0);

        when(bookmarkRepository.findSortedMemberBookmarks(eq(1L), any(Pageable.class), eq(NAME)))
                .thenReturn(travelPlacePage);

        // when
        Page<PlaceBookmarkResponse> response = memberService.getMemberBookmarks(1, 1L, NAME);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("일반 회원 탈퇴 - 작성자, 참석자 존재하는 경우")
    void deactivateMember_nativeMember1(){
        // given
        TravelSchedule schedule1 = TravelScheduleFixture.createSchedule("테스트1");
        TravelSchedule schedule2 = TravelScheduleFixture.createSchedule("테스트2");

        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);
        Member guest = MemberFixture.createNativeTypeMemberWithId(2L, "guest@email.com", profileImage);

        TravelAttendee authorAttendee = TravelAttendeeFixture.createAuthorAttendeeWithId(1L, schedule1, member);
        TravelAttendeeFixture.createGuestAttendee(schedule1, guest, EDIT);
        TravelAttendeeFixture.createGuestAttendee(schedule2, member, READ);

        DeactivateRequest request = MemberFixture.createDeactivateRequest(member.getPassword());

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(1L, AUTHOR))
                .thenReturn(List.of(authorAttendee.getAttendeeId()));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        assertDoesNotThrow(() -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));


        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
        verify(publisher).publishEvent(any(ChatDeleteEvent.class));

        String deactivate = DeactivateValue.DEACTIVATE.generate(member.getMemberId());
        assertThat(member.getEmail()).isEqualTo(deactivate);
        assertThat(member.getPassword()).isEqualTo(deactivate);
        assertThat(member.getNickname()).isEqualTo(deactivate);
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.isActive()).isFalse();
    }


    @Test
    @DisplayName("일반 회원 탈퇴 - 작성자만 존재하는 경우")
    void deactivateMember_nativeMember2(){
        // given
        TravelSchedule schedule1 = TravelScheduleFixture.createSchedule("테스트1");
        TravelSchedule schedule2 = TravelScheduleFixture.createSchedule("테스트2");

        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);


        TravelAttendee authorAttendee1 = TravelAttendeeFixture.createAuthorAttendeeWithId(1L, schedule1, member);
        TravelAttendee authorAttendee2 = TravelAttendeeFixture.createAuthorAttendeeWithId(2L, schedule2, member);


        DeactivateRequest request = MemberFixture.createDeactivateRequest(member.getPassword());

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(1L, AUTHOR))
                .thenReturn(List.of(authorAttendee1.getAttendeeId(), authorAttendee2.getAttendeeId()));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        assertDoesNotThrow(
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));


        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
        verify(publisher).publishEvent(any(ChatDeleteEvent.class));

        String deactivate = DeactivateValue.DEACTIVATE.generate(member.getMemberId());
        assertThat(member.getEmail()).isEqualTo(deactivate);
        assertThat(member.getPassword()).isEqualTo(deactivate);
        assertThat(member.getNickname()).isEqualTo(deactivate);
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.isActive()).isFalse();
    }



    @Test
    @DisplayName("일반 회원 탈퇴 - 참석자만 존재하는 경우")
    void deactivateMember_nativeMember3(){
        // given
        TravelSchedule schedule1 = TravelScheduleFixture.createSchedule("테스트1");
        TravelSchedule schedule2 = TravelScheduleFixture.createSchedule("테스트2");

        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        TravelAttendeeFixture.createGuestAttendee(schedule1, member, ALL);
        TravelAttendeeFixture.createGuestAttendee(schedule2, member, READ);


        DeactivateRequest request = MemberFixture.createDeactivateRequest(member.getPassword());

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(1L, AUTHOR))
                .thenReturn(Collections.emptyList());
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        assertDoesNotThrow(
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));


        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
        verify(publisher, never()).publishEvent(any(ChatDeleteEvent.class));

        String deactivate = DeactivateValue.DEACTIVATE.generate(member.getMemberId());
        assertThat(member.getEmail()).isEqualTo(deactivate);
        assertThat(member.getPassword()).isEqualTo(deactivate);
        assertThat(member.getNickname()).isEqualTo(deactivate);
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.isActive()).isFalse();
    }

    @Test
    @DisplayName("통합 회원 탈퇴")
    void deactivateMember_bothMember(){
        // given
        TravelSchedule schedule1 = TravelScheduleFixture.createSchedule("테스트1");
        TravelSchedule schedule2 = TravelScheduleFixture.createSchedule("테스트2");

        Member member = MemberFixture.createBothTypeMemberWithId(1L, "member@email.com", profileImage);

        SocialMemberFixture.createSocialMember(member, SocialType.KAKAO, "kakao");
        SocialMemberFixture.createSocialMember(member, SocialType.NAVER, "naver");

        TravelAttendee authorAttendee = TravelAttendeeFixture.createAuthorAttendeeWithId(1L, schedule1, member);
        TravelAttendeeFixture.createGuestAttendee(schedule2, member, READ);

        DeactivateRequest request = MemberFixture.createDeactivateRequest(member.getPassword());

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(1L, AUTHOR))
                .thenReturn(List.of(authorAttendee.getAttendeeId()));
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        assertDoesNotThrow(
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));


        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
        verify(publisher).publishEvent(any(ChatDeleteEvent.class));

        String deactivate = DeactivateValue.DEACTIVATE.generate(member.getMemberId());
        assertThat(member.getEmail()).isEqualTo(deactivate);
        assertThat(member.getPassword()).isEqualTo(deactivate);
        assertThat(member.getNickname()).isEqualTo(deactivate);
        assertThat(member.getJoinType()).isEqualTo(JoinType.BOTH);
        assertThat(member.isActive()).isFalse();
    }


    @Test
    @DisplayName("회원 탈퇴 시 일정 데이터가 존재하지 않는 경우")
    void deactivateMember_emptySchedule(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        DeactivateRequest request = MemberFixture.createDeactivateRequest(member.getPassword());

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(member.getPassword(), request.getPassword()))
                .thenReturn(true);
        when(travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(1L, AUTHOR))
                .thenReturn(new ArrayList<>());
        when(jwtUtils.getRemainingTtlSeconds(ACCESS_TOKEN))
                .thenReturn(10L);

        // when
        assertDoesNotThrow(
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));


        // then
        verify(redisService).deleteData(LOGIN, member.getMemberId());
        verify(redisService).save(eq(LOGOUT), eq(member.getMemberId()), eq(ACCESS_TOKEN), anyLong());
        verify(publisher, never()).publishEvent(any(ChatDeleteEvent.class));

        String deactivate = DeactivateValue.DEACTIVATE.generate(member.getMemberId());
        assertThat(member.getEmail()).isEqualTo(deactivate);
        assertThat(member.getPassword()).isEqualTo(deactivate);
        assertThat(member.getNickname()).isEqualTo(deactivate);
        assertThat(member.getJoinType()).isEqualTo(JoinType.NATIVE);
        assertThat(member.isActive()).isFalse();
    }

    @Test
    @DisplayName("회원 탈퇴 시 회원 데이터가 존재하지 않아 예외 발생")
    void deactivateMember_memberNotFound(){
        // given
        DeactivateRequest request = MemberFixture.createDeactivateRequest("notMember12!@");

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1000L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> memberService.deactivateMember(1000L, ACCESS_TOKEN, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);

        verify(publisher, never()).publishEvent(any(ChatDeleteEvent.class));

    }

    @Test
    @DisplayName("소셜 회원 탈퇴 요청으로 예외 발생")
    void deactivateSocialMember(){
        // given
        Member member = MemberFixture.createSocialTypeMember("member@email.com", profileImage);

        SocialMemberFixture.createSocialMember(member, SocialType.KAKAO, "kakao");
        SocialMemberFixture.createSocialMember(member, SocialType.NAVER, "naver");

        DeactivateRequest request = MemberFixture.createDeactivateRequest("incorrect_password");

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));

        // when
        UnsupportedSocialMemberException fail = assertThrows(UnsupportedSocialMemberException.class,
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));

        // then
        verify(publisher, never()).publishEvent(any(ChatDeleteEvent.class));
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_MEMBER_DEACTIVATE_NOT_ALLOWED);

    }


    @Test
    @DisplayName("회원 탈퇴 요청 시 비밀번호가 맞지 않아 예외 발생")
    void deactivateMember_incorrectPassword(){
        // given
        Member member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);

        DeactivateRequest request = MemberFixture.createDeactivateRequest("incorrect_password");

        when(memberRepository.findByIdWithSocialMembersAndProfileImage(1L))
                .thenReturn(Optional.of(member));
        when(passwordEncoder.matches(request.getPassword(), member.getPassword()))
                .thenReturn(false);

        // when
        IncorrectPasswordException fail = assertThrows(IncorrectPasswordException.class,
                () -> memberService.deactivateMember(1L, ACCESS_TOKEN, request));

        // then
        verify(publisher, never()).publishEvent(any(ChatDeleteEvent.class));
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INCORRECT_PASSWORD);
    }


}
