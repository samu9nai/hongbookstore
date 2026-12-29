package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.domain.notification.sse.EmitterRepository;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REST API, 알림 구독, 로그아웃이 access 토큰만 받는지 확인한다(SEC-07, #109).
 * 실시간 채팅(STOMP) 연결은 ChatStompAccessTest가 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccessTokenTypeTest {

    private static final String API = "/api/my/profile";
    private static final String STREAM = "/api/notifications/stream";
    private static final String LOGOUT = "/api/auth/logout";

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired EmitterRepository emitterRepository;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Value("${jwt.secret}") String secret;

    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;

    MockMvc mvc;
    User user;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        user = userRepository.save(User.builder()
                .email("token-type@example.com")
                .username("token-type")
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
    }

    @Test
    void access_토큰으로_API를_호출한다() throws Exception {
        mvc.perform(get(API).cookie(new Cookie("access_token", jwtTokenProvider.createAccessToken(user.getId()))))
                .andExpect(status().isOk());
    }

    @Test
    void refresh_토큰은_거절한다() throws Exception {
        assertRejected(jwtTokenProvider.createRefreshToken(user.getId()));
    }

    @Test
    void 종류를_적지_않은_토큰은_거절한다() throws Exception {
        assertRejected(Jwts.builder()
                .subject(user.getId().toString())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact());
    }

    private void assertRejected(String token) throws Exception {
        Cookie cookie = new Cookie("access_token", token);
        mvc.perform(get(API).cookie(cookie)).andExpect(status().isUnauthorized());
        mvc.perform(get(STREAM).cookie(cookie)).andExpect(status().isUnauthorized());
        assertThat(emitterRepository.get(user.getId())).isEmpty();
        mvc.perform(post(LOGOUT).cookie(cookie)).andExpect(status().isOk());
        verify(jwtTokenRedisRepository, never()).setIfAbsent(anyString(), anyString(), anyLong());
    }
}
