package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.SerializationUtils;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 소셜 로그인의 인가 요청 쿠키를 Java 역직렬화하지 않고, 로그인 흐름이 유지되는지 확인한다(SEC-05, #103).
 * Google의 토큰·회원 정보 API는 테스트가 띄운 로컬 서버로 대신한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OAuth2LoginCookieTest {

    private static final String COOKIE = "oauth2_auth_request";
    private static final String CALLBACK = "/login/oauth2/code/google";
    private static final String LOGIN_FAILED = "http://localhost:3000/login?error=social_login_failed";
    private static final HttpServer PROVIDER = startProvider();
    private static volatile String tokenRequest;

    @Autowired WebApplicationContext context;
    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;

    MockMvc mvc;

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        String base = "http://localhost:" + PROVIDER.getAddress().getPort();
        registry.add("spring.security.oauth2.client.provider.google.token-uri", () -> base + "/token");
        registry.add("spring.security.oauth2.client.provider.google.user-info-uri", () -> base + "/userinfo");
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.stop(0);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tokenRequest = null;
        Probe.deserialized = false;
    }

    @Test
    void 쿠키의_값을_Java_역직렬화하지_않는다() throws Exception {
        String serialized = Base64.getUrlEncoder().encodeToString(SerializationUtils.serialize(new Probe()));

        try {
            mvc.perform(get(CALLBACK).param("code", "code").param("state", "state").cookie(new Cookie(COOKIE, serialized)));
        } catch (ClassCastException ignored) {
            // 역직렬화한 뒤 형변환에 실패한 경우다. 아래에서 역직렬화 여부를 확인한다
        }

        assertThat(Probe.deserialized).isFalse();
    }

    // 차례로 Base64가 아닌 값, JSON이 아닌 값, "null", "{}", registration_id가 없는 JSON
    @ParameterizedTest
    @ValueSource(strings = {"!!!", "bm90LWpzb24", "bnVsbA", "e30",
            "eyJhdXRob3JpemF0aW9uVXJpIjoiaHR0cHM6Ly9hIiwiY2xpZW50SWQiOiJjIiwiYXR0cmlidXRlcyI6e319"})
    void 읽을_수_없는_쿠키로는_로그인에_실패한다(String value) throws Exception {
        mvc.perform(get(CALLBACK).param("code", "code").param("state", "state").cookie(new Cookie(COOKIE, value)))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(LOGIN_FAILED));
        assertThat(tokenRequest).isNull();
    }

    @Test
    void 로그인을_시작한_요청으로_콜백을_끝낸다() throws Exception {
        MvcResult start = startLogin();
        MultiValueMap<String, String> authorize = query(start.getResponse().getRedirectedUrl());

        mvc.perform(get(CALLBACK).param("code", "code").param("state", authorize.getFirst("state"))
                        .cookie(start.getResponse().getCookie(COOKIE)))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("http://localhost:3000/oauth/callback"))
                .andExpect(cookie().exists("access_token"))
                .andExpect(cookie().exists("refresh_token"));

        MultiValueMap<String, String> token = query("?" + tokenRequest);
        assertThat(token.getFirst("redirect_uri")).isEqualTo(authorize.getFirst("redirect_uri"));
        assertThat(challenge(token.getFirst("code_verifier"))).isEqualTo(authorize.getFirst("code_challenge"));
    }

    @Test
    void state가_다르면_로그인에_실패한다() throws Exception {
        MvcResult start = startLogin();

        mvc.perform(get(CALLBACK).param("code", "code").param("state", "other")
                        .cookie(start.getResponse().getCookie(COOKIE)))
                .andExpect(redirectedUrl(LOGIN_FAILED));
        assertThat(tokenRequest).isNull();
    }

    private MvcResult startLogin() throws Exception {
        return mvc.perform(get("/oauth2/authorization/google")).andExpect(status().isFound()).andReturn();
    }

    private static MultiValueMap<String, String> query(String uri) {
        MultiValueMap<String, String> params = UriComponentsBuilder.fromUriString(uri).build().getQueryParams();
        MultiValueMap<String, String> decoded = new LinkedMultiValueMap<>();
        params.forEach((name, values) -> values.forEach(value ->
                decoded.add(name, URLDecoder.decode(value, StandardCharsets.UTF_8))));
        return decoded;
    }

    private static String challenge(String verifier) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static HttpServer startProvider() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/token", exchange -> {
                tokenRequest = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                respond(exchange, "{\"access_token\":\"provider-token\",\"token_type\":\"Bearer\",\"expires_in\":3600}");
            });
            server.createContext("/userinfo", exchange ->
                    respond(exchange, "{\"sub\":\"1\",\"email\":\"oauth-cookie@example.com\",\"name\":\"학생\"}"));
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(HttpExchange exchange, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static class Probe implements Serializable {
        static volatile boolean deserialized;

        private void readObject(ObjectInputStream in) {
            deserialized = true;
        }
    }
}
