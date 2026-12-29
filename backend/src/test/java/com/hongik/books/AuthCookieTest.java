package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenProvider;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 토큰을 HttpOnly 쿠키로만 주고받는지, 재발급과 로그아웃이 쓴 토큰을 폐기하는지 확인한다(SEC-06, SEC-20, #110).
 * Redis는 메모리에 둔 집합으로 대신한다. 실시간 채팅 연결은 ChatStompAccessTest가 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthCookieTest {

    private static final String API = "/api/my/profile";
    private static final String REFRESH = "/api/auth/refresh";
    private static final String LOGOUT = "/api/auth/logout";
    private static final String ALLOWED_ORIGIN = "http://localhost:3000";

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired DeactivatedUserRepository deactivatedUserRepository;
    @Value("${jwt.secret}") String secret;

    @MockitoBean StringRedisTemplate redisTemplate;
    @MockitoSpyBean JwtTokenProvider jwtTokenProvider;

    MockMvc mvc;
    User user;
    Cookie access;
    Cookie refresh;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        fakeRedis();
        user = userRepository.save(User.builder()
                .email("auth-cookie@example.com")
                .username("auth-cookie")
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
        access = new Cookie("access_token", jwtTokenProvider.createAccessToken(user.getId()));
        refresh = new Cookie("refresh_token", jwtTokenProvider.createRefreshToken(user.getId()));
    }

    @Test
    void 쿠키의_access_토큰으로만_API를_호출한다() throws Exception {
        mvc.perform(get(API).cookie(access)).andExpect(status().isOk());
        mvc.perform(get(API).header("Authorization", "Bearer " + access.getValue())).andExpect(status().isUnauthorized());
        mvc.perform(get(API).param("token", access.getValue())).andExpect(status().isUnauthorized());
    }

    @Test
    void 토큰이_없거나_만료되면_401이고_공개_API는_그대로_쓴다() throws Exception {
        Cookie expired = new Cookie("access_token", Jwts.builder()
                .subject(user.getId().toString())
                .claim("type", "access")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact());

        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).cookie(expired)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/posts/recent").cookie(expired)).andExpect(status().isOk());
    }

    @Test
    void 재발급하면_새_토큰을_쿠키로만_주고_쓴_refresh_토큰은_폐기한다() throws Exception {
        var response = mvc.perform(post(REFRESH).cookie(refresh))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andReturn().getResponse();

        Cookie newAccess = response.getCookie("access_token");
        Cookie newRefresh = response.getCookie("refresh_token");
        assertThat(newRefresh.getValue()).isNotEqualTo(refresh.getValue());
        mvc.perform(get(API).cookie(newAccess)).andExpect(status().isOk());
        assertRefreshRejected(refresh);
        mvc.perform(post(REFRESH).cookie(newRefresh)).andExpect(status().isNoContent());
    }

    @Test
    void 토큰_쿠키는_스크립트가_읽을_수_없고_다른_사이트의_요청에_붙지_않는다() throws Exception {
        List<String> http = mvc.perform(post(REFRESH).cookie(refresh)).andReturn().getResponse().getHeaders("Set-Cookie");
        assertThat(http).hasSize(2).allSatisfy(cookie ->
                assertThat(cookie).contains("HttpOnly", "SameSite=Lax").doesNotContain("Secure"));
        assertThat(http).anySatisfy(cookie -> assertThat(cookie).startsWith("access_token=").contains("Path=/;"));
        // refresh 토큰은 재발급과 로그아웃에만 보낸다
        assertThat(http).anySatisfy(cookie -> assertThat(cookie).startsWith("refresh_token=").contains("Path=/api/auth;"));

        Cookie another = new Cookie("refresh_token", jwtTokenProvider.createRefreshToken(user.getId()));
        List<String> https = mvc.perform(post(REFRESH).secure(true).cookie(another)).andReturn().getResponse().getHeaders("Set-Cookie");
        assertThat(https).hasSize(2).allSatisfy(cookie -> assertThat(cookie).contains("Secure"));
    }

    @Test
    void 로그아웃하면_두_토큰을_모두_쓸_수_없고_쿠키를_지운다() throws Exception {
        var response = mvc.perform(post(LOGOUT).cookie(access, refresh)).andExpect(status().isOk()).andReturn().getResponse();

        assertCookiesCleared(response.getHeaders("Set-Cookie"));
        mvc.perform(get(API).cookie(access)).andExpect(status().isUnauthorized());
        assertRefreshRejected(refresh);
    }

    @Test
    void access_토큰이_만료돼_쿠키가_없어도_로그아웃하면_refresh_토큰을_폐기한다() throws Exception {
        mvc.perform(post(LOGOUT).cookie(refresh)).andExpect(status().isOk());

        assertRefreshRejected(refresh);
    }

    @Test
    void access_토큰이나_빈_값으로_재발급할_수_없다() throws Exception {
        assertRefreshRejected(new Cookie("refresh_token", access.getValue()));
        assertRefreshRejected(new Cookie("refresh_token", ""));
        mvc.perform(post(REFRESH)).andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴한_회원은_재발급할_수_없고_로그아웃은_할_수_있다() throws Exception {
        deactivatedUserRepository.save(DeactivatedUser.builder()
                .userId(user.getId())
                .deactivatedAt(LocalDateTime.now())
                .build());

        var response = mvc.perform(post(REFRESH).cookie(access, refresh)).andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertCookiesCleared(response.getHeaders("Set-Cookie"));
        mvc.perform(post(LOGOUT).cookie(access, refresh)).andExpect(status().isOk());
    }

    @Test
    void 재학생_인증을_확인해도_토큰을_주지_않고_기존_로그인에_바뀐_역할을_적용한다() throws Exception {
        User guest = userRepository.save(User.builder()
                .email("auth-guest@example.com")
                .username("auth-guest")
                .role(UserRole.USER)
                .build());
        guest.startStudentVerification("guest@g.hongik.ac.kr", "mail-token", LocalDateTime.now().plusHours(1));
        userRepository.saveAndFlush(guest);
        Cookie login = new Cookie("access_token", jwtTokenProvider.createAccessToken(guest.getId()));
        mvc.perform(get("/api/user-categories").cookie(login)).andExpect(status().isForbidden());

        mvc.perform(get("/api/users/verify-student/confirm").param("token", "mail-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(header().doesNotExist("Set-Cookie"));

        assertThat(mvc.perform(get("/api/user-categories").cookie(login)).andReturn().getResponse().getStatus()).isNotEqualTo(403);
    }

    @Test
    void 탈퇴하면_쿠키를_지운다() throws Exception {
        var response = mvc.perform(post("/api/my/deactivate").cookie(access)).andExpect(status().isOk()).andReturn().getResponse();

        assertCookiesCleared(response.getHeaders("Set-Cookie"));
        mvc.perform(get(API).cookie(access)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example", "http://localhost:3000.evil.example", "null"})
    void 허용하지_않은_출처는_상태를_바꿀_수_없다(String origin) throws Exception {
        for (HttpMethod method : List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            mvc.perform(request(method, API).cookie(access).header("Origin", origin)).andExpect(status().isForbidden());
        }
        mvc.perform(post(LOGOUT).cookie(access, refresh).header("Origin", origin)).andExpect(status().isForbidden());
        mvc.perform(post(REFRESH).cookie(refresh).header("Origin", origin)).andExpect(status().isForbidden());

        // 거절한 요청은 토큰을 폐기하지 않았고, 허용한 출처의 같은 요청은 성공한다
        mvc.perform(get(API).cookie(access)).andExpect(status().isOk());
        mvc.perform(post(REFRESH).cookie(refresh).header("Origin", ALLOWED_ORIGIN)).andExpect(status().isNoContent());
    }

    @Test
    void 검증한_직후에_만료돼도_재발급은_401이고_로그아웃은_성공한다() throws Exception {
        Cookie expired = new Cookie("refresh_token", Jwts.builder()
                .subject(user.getId().toString())
                .claim("type", "refresh")
                .expiration(Date.from(Instant.now().minusSeconds(1)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact());
        // 회원을 조회하는 동안 만료된 상황이다. 그 앞 단계는 통과한 것으로 둔다
        doReturn(true).when(jwtTokenProvider).validateRefreshToken(expired.getValue());
        doReturn(user.getId()).when(jwtTokenProvider).getUserIdFromToken(expired.getValue());

        assertRefreshRejected(expired);
        var response = mvc.perform(post(LOGOUT).cookie(expired)).andExpect(status().isOk()).andReturn().getResponse();
        assertCookiesCleared(response.getHeaders("Set-Cookie"));
    }

    private void assertRefreshRejected(Cookie token) throws Exception {
        mvc.perform(post(REFRESH).cookie(token)).andExpect(status().isUnauthorized());
    }

    private static void assertCookiesCleared(List<String> cookies) {
        assertThat(cookies).hasSize(2).allSatisfy(cookie -> assertThat(cookie).contains("Max-Age=0"));
        assertThat(cookies).anySatisfy(cookie -> assertThat(cookie).startsWith("access_token=;").contains("Path=/;"));
        assertThat(cookies).anySatisfy(cookie -> assertThat(cookie).startsWith("refresh_token=;").contains("Path=/api/auth;"));
    }

    @SuppressWarnings("unchecked")
    private void fakeRedis() {
        Set<String> keys = new HashSet<>();
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(values);
        when(redisTemplate.hasKey(anyString())).thenAnswer(call -> keys.contains(call.<String>getArgument(0)));
        when(values.setIfAbsent(anyString(), anyString(), anyLong(), any())).thenAnswer(call -> {
            // 실제 Redis도 0 이하의 유효 시간을 거절한다
            if (call.<Long>getArgument(2) <= 0) throw new IllegalArgumentException("invalid expire time");
            return keys.add(call.getArgument(0));
        });
    }
}
