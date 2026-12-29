package com.hongik.books;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.domain.comment.repository.WantedCommentRepository;
import com.hongik.books.domain.report.repository.ReportRepository;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import com.hongik.books.domain.wanted.domain.Wanted;
import com.hongik.books.domain.wanted.repository.WantedRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 신고된 구해요 글을 삭제하면 숨기고 관리자에게만 보여 주는지 실제 MySQL의 외래키로 확인한다(BE-17, BE-18, #131). */
@MySqlTest
class WantedDeleteTest {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired WantedRepository wantedRepository;
    @Autowired WantedCommentRepository wantedCommentRepository;
    @Autowired ReportRepository reportRepository;

    MockMvc mvc;
    User requester;
    User other;
    Long wantedId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        requester = saveUser("requester");
        other = saveUser("other");
        wantedId = wantedRepository.save(Wanted.builder()
                .requester(requester).title("선형대수 구해요").author("저자").price(5000)
                .category("교양").content("이번 학기에 필요해요").build()).getId();
    }

    @AfterEach
    void 저장한_데이터를_지운다() {
        reportRepository.deleteAll();
        wantedCommentRepository.deleteAll();
        wantedRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 신고된_구해요_글을_삭제하면_목록에서_사라지고_관리자에게만_보인다() throws Exception {
        mvc.perform(json(post("/api/reports"), other, "{\"type\":\"WANTED\",\"targetId\":%d,\"reason\":\"SPAM\"}".formatted(wantedId)))
                .andExpect(status().isCreated());
        expectListSize(1);

        deleteWanted();

        expectListSize(0);
        mvc.perform(get("/api/wanted/{id}", wantedId).with(login(other, "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("이번 학기에 필요해요"));
        for (User member : new User[]{requester, other}) {
            mvc.perform(get("/api/wanted/{id}", wantedId).with(login(member))).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/wanted/{id}", wantedId)).andExpect(status().isBadRequest());
    }

    @Test
    void 삭제한_구해요_글은_수정하거나_댓글을_달거나_다시_삭제할_수_없다() throws Exception {
        // 삭제하기 전에는 같은 요청이 성공한다
        mvc.perform(edit()).andExpect(status().isNoContent());
        mvc.perform(comment()).andExpect(status().isCreated());
        Long commentId = wantedCommentRepository.findAll().getFirst().getId();
        mvc.perform(reply(commentId)).andExpect(status().isCreated());

        deleteWanted();

        assertThat(wantedCommentRepository.count()).isZero();
        mvc.perform(edit()).andExpect(status().isBadRequest());
        mvc.perform(comment()).andExpect(status().isBadRequest());
        mvc.perform(reply(commentId)).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/wanted/{id}", wantedId).with(login(requester))).andExpect(status().isBadRequest());
        assertThat(wantedCommentRepository.count()).isZero();
    }

    private void expectListSize(int size) throws Exception {
        mvc.perform(get("/api/wanted")).andExpect(jsonPath("$.content", hasSize(size)));
        mvc.perform(get("/api/wanted").param("keyword", "선형대수")).andExpect(jsonPath("$.content", hasSize(size)));
    }

    private void deleteWanted() throws Exception {
        mvc.perform(delete("/api/wanted/{id}", wantedId).with(login(requester))).andExpect(status().isNoContent());
    }

    private MockHttpServletRequestBuilder edit() {
        return json(put("/api/wanted/{id}", wantedId), requester, """
                {"title":"새 제목","author":"저자","condition":"상","price":4000,"category":"교양","content":"새 본문"}""");
    }

    private MockHttpServletRequestBuilder comment() {
        return json(post("/api/wanted/{id}/comments", wantedId), other, "{\"content\":\"저 있어요\"}");
    }

    private MockHttpServletRequestBuilder reply(Long commentId) {
        return json(post("/api/wanted/{id}/comments/{commentId}/replies", wantedId, commentId), requester, "{\"content\":\"감사해요\"}");
    }

    private User saveUser(String name) {
        return userRepository.save(User.builder()
                .email(name + "@example.com").username(name).role(UserRole.STUDENT).studentVerified(true).build());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, User user, String body) {
        return request.with(login(user)).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static RequestPostProcessor login(User user) {
        return login(user, "ROLE_STUDENT");
    }

    private static RequestPostProcessor login(User user, String role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new LoginUserDTO(user.getId(), user.getEmail()), null, AuthorityUtils.createAuthorityList(role)));
    }
}
