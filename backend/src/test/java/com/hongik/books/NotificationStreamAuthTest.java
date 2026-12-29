package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.domain.notification.service.NotificationService;
import com.hongik.books.domain.notification.sse.EmitterRepository;
import com.hongik.books.domain.user.domain.DeactivatedUser;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.DeactivatedUserRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 알림 구독(SSE)이 다른 API와 같은 JWT 검사를 거치는지 확인한다(SEC-03, #99).
 * 거절한 요청은 401을 받고 emitter를 등록하지 않아야 한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationStreamAuthTest {

    private static final String STREAM = "/api/notifications/stream";

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired DeactivatedUserRepository deactivatedUserRepository;
    @Autowired EmitterRepository emitterRepository;
    @Autowired NotificationService notificationService;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Value("${jwt.secret}") String secret;

    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;

    MockMvc mvc;
    User user;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        user = userRepository.save(User.builder()
                .email("stream@example.com")
                .username("stream")
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
    }

    @Test
    void 유효한_토큰의_주인은_자기_알림을_받는다() throws Exception {
        MvcResult result = mvc.perform(get(STREAM).cookie(new Cookie("access_token", jwtTokenProvider.createAccessToken(user.getId()))))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        notificationService.notifyReservationCompleted(user.getId(), 1L, 2L, 3L);

        assertThat(result.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("\"type\":\"PING\"")
                .contains("\"type\":\"RESERVATION_COMPLETED\"");
    }

    @Test
    void 다른_키로_서명한_토큰은_거절한다() throws Exception {
        String forged = token("another-secret-key-that-is-long-enough-for-hmac-sha", Instant.now().plusSeconds(3600));

        assertRejected(forged);
    }

    @Test
    void 서명이_없는_토큰은_거절한다() throws Exception {
        String unsigned = Jwts.builder().subject(user.getId().toString()).claim("type", "access").compact();

        assertRejected(unsigned);
    }

    @Test
    void 만료된_토큰은_거절한다() throws Exception {
        assertRejected(token(secret, Instant.now().minusSeconds(60)));
    }

    @Test
    void 로그아웃한_토큰은_거절한다() throws Exception {
        String loggedOut = jwtTokenProvider.createAccessToken(user.getId());
        when(jwtTokenRedisRepository.hasKey(loggedOut)).thenReturn(true);

        assertRejected(loggedOut);
    }

    @Test
    void 탈퇴한_회원의_토큰은_거절한다() throws Exception {
        deactivatedUserRepository.save(DeactivatedUser.builder()
                .userId(user.getId())
                .deactivatedAt(LocalDateTime.now())
                .build());

        assertRejected(jwtTokenProvider.createAccessToken(user.getId()));
    }

    @Test
    void 토큰이_없으면_거절한다() throws Exception {
        mvc.perform(get(STREAM)).andExpect(status().isUnauthorized());
    }

    @Test
    void 주소의_토큰은_받지_않는다() throws Exception {
        mvc.perform(get(STREAM).param("token", jwtTokenProvider.createAccessToken(user.getId())))
                .andExpect(status().isUnauthorized());
    }

    private void assertRejected(String token) throws Exception {
        mvc.perform(get(STREAM).cookie(new Cookie("access_token", token))).andExpect(status().isUnauthorized());
        assertThat(emitterRepository.get(user.getId())).isEmpty();
    }

    private String token(String key, Instant expiration) {
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("type", "access")
                .expiration(Date.from(expiration))
                .signWith(Keys.hmacShaKeyFor(key.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
