package com.triptune.member.service;

import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.bookmark.enums.BookmarkSortType;
import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.bookmark.repository.dto.PlaceBookmarkQueryDto;
import com.triptune.email.dto.request.EmailRequest;
import com.triptune.email.exception.EmailVerifyException;
import com.triptune.email.service.EmailService;
import com.triptune.global.exception.DataExistException;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.redis.RedisService;
import com.triptune.global.redis.enums.RedisKeyType;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.security.jwt.TokenType;
import com.triptune.global.security.jwt.exception.CustomJwtUnAuthorizedException;
import com.triptune.global.security.jwt.JwtUtils;
import com.triptune.global.util.PageUtils;
import com.triptune.member.entity.SocialMember;
import com.triptune.member.exception.InvalidPasswordResetTokenException;
import com.triptune.member.service.dto.LoginResult;
import com.triptune.member.dto.request.*;
import com.triptune.member.dto.response.MemberInfoResponse;
import com.triptune.member.dto.response.RefreshTokenResponse;
import com.triptune.member.entity.Member;
import com.triptune.member.exception.FailLoginException;
import com.triptune.member.exception.IncorrectPasswordException;
import com.triptune.member.exception.UnsupportedSocialMemberException;
import com.triptune.member.repository.MemberRepository;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.service.ProfileImageService;
import com.triptune.attendee.entity.TravelAttendee;
import com.triptune.chat.repository.ChatMessageRepository;
import com.triptune.attendee.repository.TravelAttendeeRepository;
import com.triptune.route.repository.TravelRouteRepository;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.schedule.repository.TravelScheduleRepository;
import com.triptune.travel.dto.response.PlaceBookmarkResponse;
import jakarta.annotation.Nonnull;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final RedisService redisService;
    private final ProfileImageService profileImageService;
    private final TravelRouteRepository travelRouteRepository;
    private final TravelAttendeeRepository travelAttendeeRepository;
    private final TravelScheduleRepository travelScheduleRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final BookmarkRepository bookmarkRepository;
    private final S3ObjectManager s3ObjectManager;


    @Transactional
    public void join(JoinRequest joinRequest) {
        validateUniqueEmail(joinRequest.getEmail());
        validateUniqueNickname(joinRequest.getNickname());
        validateVerifiedEmail(joinRequest.getEmail());

        ProfileImage profileImage = profileImageService.saveDefaultProfileImage();

        Member member = Member.createNativeMember(
                joinRequest.getEmail(),
                passwordEncoder.encode(joinRequest.getPassword()),
                joinRequest.getNickname(),
                profileImage
        );
        memberRepository.save(member);

        redisService.deleteData(RedisKeyType.EMAIL_VERIFIED, joinRequest.getEmail());
    }


    public LoginResult login(LoginRequest loginRequest) {
        Member member = memberRepository.findByEmail(loginRequest.getEmail())
                .orElseThrow(() -> new FailLoginException(ErrorCode.FAILED_LOGIN));

        if(!passwordEncoder.matches(loginRequest.getPassword(), member.getPassword())){
            throw new FailLoginException(ErrorCode.FAILED_LOGIN);
        }

        String accessToken = jwtUtils.createAccessToken(member.getMemberId());
        String refreshToken = jwtUtils.createRefreshToken(member.getMemberId());

        redisService.save(
                RedisKeyType.LOGIN,
                member.getMemberId(),
                refreshToken,
                jwtUtils.getRefreshTokenTtlSeconds()
        );

        return new LoginResult(accessToken, refreshToken, member.getNickname());
    }


    public void logout(LogoutRequest logoutRequest, String accessToken) {
        Member member = getMemberByNickname(logoutRequest.getNickname());
        redisMemberLogout(member.getMemberId(), accessToken, member);
    }

    private Member getMemberByNickname(String nickname){
        return memberRepository.findByNickname(nickname)
                .orElseThrow(() ->  new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));
    }


    public RefreshTokenResponse refreshToken(String refreshToken) {
        jwtUtils.validateToken(TokenType.REFRESH, refreshToken);
        Long memberId = jwtUtils.getMemberIdByToken(refreshToken);

        validateSavedRefreshToken(memberId, refreshToken);

        String newAccessToken = jwtUtils.createAccessToken(memberId);
        log.info("access token 재발급 완료 - memberId: {}", memberId);

        return RefreshTokenResponse.of(newAccessToken);
    }


    private void validateSavedRefreshToken(Long memberId, String refreshToken){
        String savedRefreshToken = redisService.getData(RedisKeyType.LOGIN, memberId);

        if(!refreshToken.equals(savedRefreshToken)){
            throw new CustomJwtUnAuthorizedException(ErrorCode.MISMATCH_REFRESH_TOKEN);
        }
    }

    public void findPassword(FindPasswordRequest passwordRequest) throws MessagingException {
        Long memberId = memberRepository.findMemberIdByEmail(passwordRequest.getEmail())
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));

        emailService.sendResetPasswordEmail(memberId, passwordRequest.getEmail());
    }


    @Transactional
    public void resetPassword(ResetPasswordRequest passwordRequest) {
        String passwordToken = passwordRequest.getPasswordToken();

        jwtUtils.validateToken(TokenType.PASSWORD, passwordToken);
        Long memberId = jwtUtils.getMemberIdByToken(passwordToken);

        validateResetPasswordToken(memberId, passwordToken);

        Member member = getMemberById(memberId);
        String encodedPassword = passwordEncoder.encode(passwordRequest.getPassword());
        member.resetPassword(encodedPassword);

        redisService.deleteData(RedisKeyType.RESET_PASSWORD, memberId);
        redisService.deleteData(RedisKeyType.LOGIN, memberId);
    }

    private void validateResetPasswordToken(Long memberId, String passwordToken) {
        String savedPasswordToken = redisService.getData(RedisKeyType.RESET_PASSWORD, memberId);

        if (!passwordToken.equals(savedPasswordToken)) {
            throw new InvalidPasswordResetTokenException(ErrorCode.INVALID_CHANGE_PASSWORD_TOKEN);
        }
    }


    @Transactional
    public void changePassword(Long memberId, ChangePasswordRequest passwordRequest){
        Member member = getMemberById(memberId);

        validateSocialMember(member, ErrorCode.SOCIAL_MEMBER_PASSWORD_CHANGE_NOT_ALLOWED);

        if(!passwordEncoder.matches(passwordRequest.getNowPassword(), member.getPassword())){
            throw new IncorrectPasswordException(ErrorCode.INCORRECT_PASSWORD);
        }

        member.updatePassword(passwordEncoder.encode(passwordRequest.getNewPassword()));
    }


    public MemberInfoResponse getMemberInfo(Long memberId) {
        Member member = memberRepository.findByIdWithProfileImage(memberId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));

        String profileImageUrl = s3ObjectManager.generateS3ObjectUrl(member.getProfileImage().getS3ObjectKey());
        return MemberInfoResponse.from(member, profileImageUrl);
    }


    @Transactional
    public void changeNickname(Long memberId, ChangeNicknameRequest changeNicknameRequest) {
        validateUniqueNickname(changeNicknameRequest.getNickname());

        Member member = getMemberById(memberId);
        member.updateNickname(changeNicknameRequest.getNickname());
    }

    @Transactional
    public void changeEmail(Long memberId, EmailRequest emailRequest) {
        validateUniqueEmail(emailRequest.getEmail());
        validateVerifiedEmail(emailRequest.getEmail());

        Member member = getMemberById(memberId);
        member.updateEmail(emailRequest.getEmail());

        redisService.deleteData(RedisKeyType.EMAIL_VERIFIED, emailRequest.getEmail());
    }

    private void validateUniqueEmail(String email){
        if(memberRepository.existsByEmail(email)){
            throw new DataExistException(ErrorCode.ALREADY_EXISTED_EMAIL);
        }
    }

    private void validateVerifiedEmail(String email){
        String isVerified = redisService.getData(RedisKeyType.EMAIL_VERIFIED, email);

        if(isVerified == null || !isVerified.equals(RedisKeyType.EMAIL_VERIFIED_VALUE)){
            throw new EmailVerifyException(ErrorCode.NOT_VERIFIED_EMAIL);
        }
    }

    public Page<PlaceBookmarkResponse> getMemberBookmarks(int page, Long memberId, BookmarkSortType sortType) {
        Pageable pageable = PageUtils.bookmarkPageable(page);
        Page<PlaceBookmarkQueryDto> travelPlaces = bookmarkRepository.findSortedMemberBookmarks(memberId, pageable, sortType);

        List<PlaceBookmarkResponse> contents = travelPlaces.getContent()
                .stream()
                .map(place -> {
                    String thumbnailUrl = s3ObjectManager.generateS3ObjectUrl(place.getThumbnailS3ObjectKey());
                    return PlaceBookmarkResponse.of(place, thumbnailUrl);
                })
                .toList();

        return PageUtils.createPage(contents, travelPlaces.getPageable(), travelPlaces.getTotalElements());
    }

    @Transactional
    public void deactivateMember(Long memberId, String accessToken, DeactivateRequest deactivateRequest) {
        // 1. 회원 조회
        Member member = getMemberWithProfile(memberId);

        // 2. 소셜 회원인지, 비밀번호 맞는지 먼저 확인
        validateSocialMember(member, ErrorCode.SOCIAL_MEMBER_DEACTIVATE_NOT_ALLOWED);
        if(!passwordEncoder.matches(deactivateRequest.getPassword(), member.getPassword())){
            throw new IncorrectPasswordException(ErrorCode.INCORRECT_PASSWORD);
        }

        // 3. 프로필 이미지 기본으로 변경
        profileImageService.changeDefaultProfileImage(member);

        // 4. 일정 관련 데이터 삭제
        deleteMemberSchedules(memberId);

        // 5. 북마크 삭제
        bookmarkRepository.deleteAllByMemberId(memberId);

        // 6. 익명 데이터로 변경 (닉네임, 아이디, 비밀번호, 리프레시 토큰, 이메일)
        member.deactivate();

        // 7. 로그아웃
        redisMemberLogout(memberId, accessToken, member);
    }

    private void deleteMemberSchedules(Long memberId) {
        // 작성자인 일정 Ids
        List<Long> authorScheduleIds = travelAttendeeRepository.findScheduleIdsByMemberIdAndRole(memberId, AttendeeRole.AUTHOR);

        travelAttendeeRepository.deleteAllByMemberId(memberId);                 // 탈퇴 회원의 참석자 데이터 삭제
        chatMessageRepository.deleteAllByScheduleIdIn(authorScheduleIds);       // 채팅 삭제
        travelRouteRepository.deleteAllByScheduleIds(authorScheduleIds);        // 여행 루트 삭제
        travelAttendeeRepository.deleteAllByScheduleIdIn(authorScheduleIds);    // 해당 일정의 참석자들 데이터 삭제
        travelScheduleRepository.deleteAllByIdInBatch(authorScheduleIds);       // 일정 삭제

    }

    @Nonnull
    private static List<Long> extractAuthorScheduleId(List<TravelAttendee> attendees) {
        return attendees.stream()
                .filter(attendee -> attendee.getRole().isAuthor())
                .map(attendee -> attendee.getTravelSchedule().getScheduleId())
                .toList();
    }

    private void validateSocialMember(Member member, ErrorCode errorCode) {
        if (member.isSocialMember()){
            throw new UnsupportedSocialMemberException(errorCode);
        }
    }

    private Member getMemberWithProfile(Long memberId){
        return memberRepository.findByIdWithSocialMembersAndProfileImage(memberId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));
    }


    private void validateUniqueNickname(String nickname){
        if(memberRepository.existsByNickname(nickname)){
            throw new DataExistException(ErrorCode.ALREADY_EXISTED_NICKNAME);
        }
    }


    private Member getMemberById(Long memberId){
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));
    }



    private void redisMemberLogout(Long memberId, String accessToken, Member member) {
        redisService.deleteData(RedisKeyType.LOGIN, memberId);

        long remainingTtl = jwtUtils.getRemainingTtlSeconds(accessToken);
        if (remainingTtl > 0){
            redisService.save(
                    RedisKeyType.LOGOUT,
                    member.getMemberId(),
                    accessToken,
                    remainingTtl
            );
        }
    }





}
