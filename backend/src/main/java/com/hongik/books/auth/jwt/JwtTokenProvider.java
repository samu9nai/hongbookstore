package com.hongik.books.auth.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;


/**
 * JWT 토큰 생성 및 검증을 담당하는 컴포넌트
 * - HS256 대칭키로 JWT 발급
 * - 토큰 유효성 검증 및 사용자 정보 추출
 */
@Component
@Slf4j
public class JwtTokenProvider {
    private static final String TYPE_CLAIM = "type";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final SecretKey secretKey;

    @Value("${jwt.token-validity-in-seconds}")
    private long accessTokenValiditySeconds;

    @Value("${jwt.refresh-token-validity-in-seconds}")
    private long refreshTokenValiditySeconds;

    // 생성자에서 비밀키 초기화 - 의존성 주입
    public JwtTokenProvider(@Value("${jwt.secret}") String secret) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

    }

    /**
     * Authentication 객체 대신 사용자의 고유 ID(PK)를 직접 받아서 토큰을 생성
     * 이 메서드는 OAuth2 로그인 성공 핸들러(OAuth2LoginSuccessHandler)에서 호출
     */
    // Access JWT 토큰을 생성
    public String createAccessToken(Long userId) {
        return generateToken(userId.toString(), ACCESS, accessTokenValiditySeconds * 1000L);
    }

    // Refresh JWT 토큰을 생성
    public String createRefreshToken(Long userId) {
        return generateToken(userId.toString(), REFRESH, refreshTokenValiditySeconds * 1000L);
    }

    // access 토큰의 유효성 검사
    // 유효한 access 토큰일 경우 true, refresh 토큰이거나 유효하지 않으면 false 리턴
    public boolean validateAccessToken(String token) {
        return isValid(token, ACCESS);
    }

    // refresh 토큰의 유효성 검사
    public boolean validateRefreshToken(String token) {
        return isValid(token, REFRESH);
    }

    private boolean isValid(String token, String type) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }

        try {
            Jwts.parser()
                    .verifyWith(secretKey)
                    .require(TYPE_CLAIM, type)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            log.debug("토큰 검증 실패: {}", e.getMessage());
            return false;
        }
    }

    // 토큰에서 사용자 ID(PK)를 추출
    public Long getUserIdFromToken(String token) {
        String subject = getSubjectFromToken(token);
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException e) {
            log.error("토큰의 subject를 Long 타입으로 변환할 수 없습니다: {}", subject);
            throw new IllegalArgumentException("유효하지 않은 토큰의 subject 입니다.", e);
        }
    }

    // 토큰의 'subject' 클레임을 문자열 그대로 반환
    public String getSubjectFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("토큰이 null이거나 비어 있습니다.");
        }

        try {
            return Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .getSubject();
        } catch (Exception e) {
            log.error("토큰에서 subject 추출 실패: {}", e.getMessage());
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.", e);
        }
    }

    // 토큰의 남은 유효 시간(밀리초). Redis에 TTL을 설정할 때 쓴다. 이미 만료됐으면 0 이하다
    public long getExpiration(String token) {
        Date expirationDate;
        try {
            expirationDate = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .getExpiration();
        } catch (ExpiredJwtException e) {
            expirationDate = e.getClaims().getExpiration();
        }
        long now = new Date().getTime();
        return expirationDate.getTime() - now;
    }

    // JWT 토큰 생성
    private String generateToken(String subject, String type, long validityMilliseconds) {
        Date now = new Date();
        Date validity = new Date(now.getTime() + validityMilliseconds);

        return Jwts.builder()
                .id(UUID.randomUUID().toString()) // 같은 초에 만든 토큰도 따로 폐기할 수 있게 구분한다
                .subject(subject)
                .claim(TYPE_CLAIM, type)
                .issuedAt(now)
                .expiration(validity)
                .signWith(this.secretKey)
                .compact();
    }
}