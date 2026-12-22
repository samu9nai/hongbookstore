package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.oneOf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 회원 공개 조회 API가 email·univEmail을 노출하지 않고,
 * 제거된 PUT·DELETE /api/users/{userId} 경로가 405로 거절되는지 확인한다(SEC-01, D-07, #89).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserApiAccessTest {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired JwtTokenProvider jwtTokenProvider;

    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;

    MockMvc mvc;
    User target;
    User viewer;
    User admin;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        target = userRepository.save(User.builder()
                .email("target@example.com")
                .univEmail("target@g.hongik.ac.kr")
                .username("target")
                .profileImagePath("/uploads/profile.png")
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
        viewer = userRepository.save(User.builder()
                .email("viewer@example.com")
                .username("viewer")
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
        admin = userRepository.save(User.builder()
                .email("admin@example.com")
                .username("admin")
                .role(UserRole.ADMIN)
                .studentVerified(true)
                .build());
    }

    @Test
    void 회원_공개_조회_응답에_이메일과_학교이메일이_포함되지_않는다() throws Exception {
        mvc.perform(get("/api/users/" + target.getId())
                        .header("Authorization", bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(target.getId()))
                .andExpect(jsonPath("$.data.username").value("target"))
                .andExpect(jsonPath("$.data.studentVerified").value(true))
                .andExpect(jsonPath("$.data.profileImageUrl").value("/uploads/profile.png"))
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.univEmail").doesNotExist())
                .andExpect(content().string(not(containsString("target@example.com"))))
                .andExpect(content().string(not(containsString("target@g.hongik.ac.kr"))));
    }

    @Test
    void 없는_회원_공개_조회는_404를_돌려준다() throws Exception {
        mvc.perform(get("/api/users/999999")
                        .header("Authorization", bearer(viewer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 내_프로필_조회와_수정은_기존_계약을_유지한다() throws Exception {
        mvc.perform(get("/api/my/profile")
                        .header("Authorization", bearer(target)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("target@example.com"))
                .andExpect(jsonPath("$.data.univEmail").value("target@g.hongik.ac.kr"));

        mvc.perform(patch("/api/my/profile")
                        .header("Authorization", bearer(target))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"renamed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.username").value("renamed"))
                .andExpect(jsonPath("$.data.email").value("target@example.com"));
    }

    @Test
    void PUT_회원_수정_경로는_제거되어_405를_반환하고_정보가_바뀌지_않는다() throws Exception {
        for (User caller : new User[]{viewer, admin}) {
            mvc.perform(put("/api/users/" + target.getId())
                            .header("Authorization", bearer(caller))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"hacked\"}"))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(header().string("Allow", "GET"))
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertThat(userRepository.findById(target.getId()).orElseThrow().getUsername()).isEqualTo("target");
    }

    @Test
    void DELETE_회원_삭제_경로는_제거되어_405를_반환하고_회원이_삭제되지_않는다() throws Exception {
        for (User caller : new User[]{viewer, admin}) {
            mvc.perform(delete("/api/users/" + target.getId())
                            .header("Authorization", bearer(caller)))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(header().string("Allow", "GET"))
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertThat(userRepository.existsById(target.getId())).isTrue();
    }

    @Test
    void 인증_없이_회원_공개_조회를_호출하면_로그인_화면으로_보낸다() throws Exception {
        mvc.perform(get("/api/users/" + target.getId()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", oneOf("/login", "http://localhost/login")));
    }

    private String bearer(User user) {
        return "Bearer " + jwtTokenProvider.createAccessToken(user.getId());
    }
}
