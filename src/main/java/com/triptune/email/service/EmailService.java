package com.triptune.email.service;

import com.triptune.email.dto.request.EmailRequest;
import com.triptune.email.dto.request.EmailTemplateRequest;
import com.triptune.email.dto.request.VerifyAuthRequest;
import com.triptune.email.exception.EmailSendException;
import com.triptune.email.exception.EmailVerifyException;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataExistException;
import com.triptune.member.dto.request.FindPasswordRequest;
import com.triptune.global.redis.enums.RedisKeyType;
import com.triptune.global.security.jwt.JwtUtils;
import com.triptune.global.redis.RedisService;
import com.triptune.member.repository.MemberRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Random;

import static com.triptune.global.redis.enums.RedisKeyType.EMAIL_VERIFIED_VALUE;

@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class EmailService {

    private static final String IMAGE_FOLDER_PATH = "static/images/";
    private static final String LOGO_IMAGE_NAME = "logo-removebg.png";

    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int AUTH_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RedisService redisService;
    private final JavaMailSender javaMailSender;
    private final JwtUtils jwtUtils;
    private final TemplateEngine templateEngine;
    private final MemberRepository memberRepository;


    @Value("${spring.mail.username}")
    private String senderEmail;

    @Value("${app.frontend.change-password.url}")
    private String passwordURL;

    @Value("${app.backend.email.certification-duration}")
    private long certificationDuration;

    @Value("${app.backend.email.verification-duration}")
    private long verificationDuration;

    @Value("${app.backend.email.reset-password-duration}")
    private long resetPasswordDuration;


    public void sendCertificationEmail(EmailRequest emailRequest) throws MessagingException {
        String email = emailRequest.getEmail();
        validateUniqueEmail(email);

        String authCode = createAuthCode();

        EmailTemplateRequest templateRequest = new EmailTemplateRequest(
                "[TripTune] 이메일 인증 코드가 발급되었습니다.",
                email,
                Map.of("authCode", authCode),
                "certification-email"
        );

        MimeMessage emailForm = createEmailTemplate(templateRequest);

        redisService.save(
                RedisKeyType.EMAIL_AUTH_CODE,
                email,
                authCode,
                certificationDuration
        );

        try{
            javaMailSender.send(emailForm);
        } catch (MailException e){
            log.error("이메일 인증 코드 전송 실패");
            redisService.deleteData(RedisKeyType.EMAIL_AUTH_CODE, email);
            throw new EmailSendException(ErrorCode.FAIL_SEND_EMAIL);
        }

        log.info("이메일 인증 코드 전송 완료");
    }


    private void validateUniqueEmail(String email){
        if(memberRepository.existsByEmail(email)){
            throw new DataExistException(ErrorCode.ALREADY_EXISTED_EMAIL);
        }
    }


    public String createAuthCode() {
        StringBuilder sb = new StringBuilder(AUTH_LENGTH);
        for (int i = 0; i < AUTH_LENGTH; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }


    public void verifyAuthCode(VerifyAuthRequest authRequest){
        String savedAuthCode = redisService.getData(RedisKeyType.EMAIL_AUTH_CODE, authRequest.getEmail());
        if(savedAuthCode == null){
            throw new EmailVerifyException(ErrorCode.INVALID_AUTH_CODE);
        }

        validateAuthCode(authRequest.getAuthCode(), savedAuthCode);

        redisService.save(
                RedisKeyType.EMAIL_VERIFIED,
                authRequest.getEmail(),
                RedisKeyType.EMAIL_VERIFIED_VALUE,
                verificationDuration
        );

        // 인증 후 삭제
        redisService.deleteData(RedisKeyType.EMAIL_AUTH_CODE, authRequest.getEmail());
    }

    private static void validateAuthCode(String authCode, String savedAuthCode) {
        if(!savedAuthCode.equals(authCode)){
            throw new EmailVerifyException(ErrorCode.INCORRECT_AUTH_CODE);
        }
    }


    public void sendResetPasswordEmail(Long memberId, String email) throws MessagingException {
        String passwordToken = jwtUtils.createPasswordToken(memberId);
        String resetPasswordURL = passwordURL + passwordToken;

        EmailTemplateRequest templateRequest = new EmailTemplateRequest(
                "[TripTune] 비밀번호 재설정을 위한 안내 메일입니다.",
                email,
                Map.of("resetPasswordURL", resetPasswordURL),
                "reset-password-email"
        );

        MimeMessage emailForm = createEmailTemplate(templateRequest);

        redisService.save(
                RedisKeyType.RESET_PASSWORD,
                memberId,
                passwordToken,
                resetPasswordDuration
        );

        try{
            javaMailSender.send(emailForm);
        } catch (MailException e){
            log.error("비밀번호 초기화 이메일 전송 실패 : {}", memberId);
            redisService.deleteData(RedisKeyType.RESET_PASSWORD, memberId);
            throw new EmailSendException(ErrorCode.FAIL_SEND_EMAIL);
        }

        log.info("비밀번호 초기화 이메일 전송 완료 : {}", memberId);
    }

    private MimeMessage createEmailTemplate(EmailTemplateRequest templateRequest) throws MessagingException {
        MimeMessage message = javaMailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        helper.setSubject(templateRequest.subject());
        helper.setTo(templateRequest.recipientEmail());
        helper.setCc(senderEmail);

        Context context = new Context();
        templateRequest.emailValues().forEach(context::setVariable);

        String emailHTML = templateEngine.process(templateRequest.templateName(), context);
        helper.setText(emailHTML, true);

        helper.addInline("image", new ClassPathResource(IMAGE_FOLDER_PATH + LOGO_IMAGE_NAME));

        return message;
    }

}
