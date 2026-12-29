package com.hongik.books.auth.jwt;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * access·refresh 토큰을 담는 쿠키를 쓰고 지운다(D-03).
 * refresh 토큰은 재발급과 로그아웃(/api/auth)에만 보낸다.
 */
@Component
public class AuthCookies {
    public static final String ACCESS_TOKEN = "access_token";
    public static final String REFRESH_TOKEN = "refresh_token";
    private static final String ACCESS_PATH = "/";
    private static final String REFRESH_PATH = "/api/auth";

    @Value("${jwt.token-validity-in-seconds}")
    private long accessTokenValiditySeconds;

    @Value("${jwt.refresh-token-validity-in-seconds}")
    private long refreshTokenValiditySeconds;

    public void write(HttpServletRequest request, HttpServletResponse response, AuthTokens tokens) {
        add(request, response, ACCESS_TOKEN, tokens.accessToken(), ACCESS_PATH, accessTokenValiditySeconds);
        add(request, response, REFRESH_TOKEN, tokens.refreshToken(), REFRESH_PATH, refreshTokenValiditySeconds);
    }

    public void clear(HttpServletRequest request, HttpServletResponse response) {
        add(request, response, ACCESS_TOKEN, "", ACCESS_PATH, 0);
        add(request, response, REFRESH_TOKEN, "", REFRESH_PATH, 0);
    }

    // 로컬은 http라서 Secure를 요청에 맞춘다
    private void add(HttpServletRequest request, HttpServletResponse response,
                     String name, String value, String path, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .path(path)
                .maxAge(maxAgeSeconds)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
