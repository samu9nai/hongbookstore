package com.hongik.books;

import com.hongik.books.auth.controller.LocalLoginController;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * local 프로필의 개발용 로그인을 확인한다(OPS-12, #114).
 * 다른 프로필에서 꺼지는지는 LocalLoginProfileTest가 확인한다.
 */
@SpringBootTest
@ActiveProfiles({"local", "test"})
@Transactional
class LocalLoginTest {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;

    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void 소셜_로그인과_같은_주소로_토큰을_넘기고_그_토큰으로_API를_호출한다() throws Exception {
        String location = login("seller");

        assertThat(location).startsWith("http://localhost:3000/oauth/callback?");
        String token = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("accessToken");
        mvc.perform(get("/api/my/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void 테스트_회원은_재학생이고_다시_로그인해도_늘어나지_않는다() throws Exception {
        long before = userRepository.count();

        login("seller");
        login("seller");
        login("buyer");

        assertThat(userRepository.count()).isEqualTo(before + 2);
        User seller = userRepository.findByEmail("seller" + LocalLoginController.EMAIL_DOMAIN).orElseThrow();
        assertThat(seller.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(seller.isStudentVerified()).isTrue();
    }

    @Test
    void 정해_둔_테스트_회원이_아니면_404다() throws Exception {
        long before = userRepository.count();

        mvc.perform(get("/api/auth/local-login/admin")).andExpect(status().isNotFound());

        assertThat(userRepository.count()).isEqualTo(before);
    }

    private String login(String account) throws Exception {
        return mvc.perform(get("/api/auth/local-login/" + account))
                .andExpect(status().isFound())
                .andReturn().getResponse().getRedirectedUrl();
    }
}
