package com.triptune.global.security.exception;

import com.triptune.global.message.ErrorCode;
import com.triptune.global.security.jwt.JwtErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {
    // 인증이 안된 익명의 회원이 인증이 필요한 엔드포인트로 접근한 경우 발생

    private final JwtErrorResponseWriter jwtErrorResponseWriter;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException {
        log.warn("[{}] {} {} - Authorization 헤더 {}",
                ErrorCode.UNAUTHORIZED_ACCESS,
                request.getMethod(),
                request.getRequestURI(),
                request.getHeader("Authorization") != null ? "있음" : "없음");

        jwtErrorResponseWriter.write(response, ErrorCode.UNAUTHORIZED_ACCESS);

    }
}
