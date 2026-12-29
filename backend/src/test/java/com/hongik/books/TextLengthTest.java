package com.hongik.books;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.domain.book.repository.BookRepository;
import com.hongik.books.domain.chat.domain.ChatMessage;
import com.hongik.books.domain.chat.domain.ChatRoom;
import com.hongik.books.domain.chat.repository.ChatMessageRepository;
import com.hongik.books.domain.chat.repository.ChatRoomRepository;
import com.hongik.books.domain.post.domain.SalePost;
import com.hongik.books.domain.post.repository.SalePostRepository;
import com.hongik.books.domain.report.repository.ReportRepository;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 긴 판매글 본문과 채팅 메시지를 실제 MySQL에 저장하고, 길이 초과와 중복을 구분해 안내하는지 확인한다(BE-15, #122). */
@MySqlTest
class TextLengthTest {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired BookRepository bookRepository;
    @Autowired SalePostRepository salePostRepository;
    @Autowired ChatRoomRepository chatRoomRepository;
    @Autowired ChatMessageRepository chatMessageRepository;
    @Autowired ReportRepository reportRepository;

    MockMvc mvc;
    User seller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        seller = saveUser("seller");
    }

    @AfterEach
    void 저장한_데이터를_지운다() {
        reportRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatRoomRepository.deleteAll();
        salePostRepository.deleteAll();
        bookRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 판매글_본문은_입력_제한인_한글_5000자까지_저장한다() throws Exception {
        String content = "가".repeat(5000);

        SalePost saved = createPost(content);

        assertThat(saved.getPostContent()).isEqualTo(content);
    }

    @Test
    void 채팅_메시지는_255바이트를_넘어도_저장한다() throws Exception {
        String message = "가".repeat(5000);
        User buyer = saveUser("buyer");
        SalePost salePost = createPost("본문");
        ChatRoom room = chatRoomRepository.save(
                ChatRoom.builder().salePost(salePost).seller(seller).buyer(buyer).build());

        Long id = chatMessageRepository.save(ChatMessage.builder()
                .chatRoom(room).salePost(salePost).sender(buyer).receiver(seller).message(message).build()).getId();

        assertThat(chatMessageRepository.findById(id).orElseThrow().getMessage()).isEqualTo(message);
    }

    @Test
    void 길이를_넘은_값은_중복이라고_안내하지_않는다() throws Exception {
        // 장소 분류 이름은 컬럼이 80자이고 입력 제한이 없다
        mvc.perform(post("/api/user-categories").with(login(seller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "가".repeat(81) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("입력한 값을 저장할 수 없습니다. 길이와 형식을 다시 확인해 주세요."));
    }

    @Test
    void 중복된_값은_이미_사용_중이라고_안내한다() throws Exception {
        // 같은 판매글을 두 번 신고하면 유일성 제약을 어긴다
        String report = "{\"type\":\"SALE_POST\",\"targetId\":%d,\"reason\":\"SPAM\"}".formatted(createPost("본문").getId());
        mvc.perform(post("/api/reports").with(login(seller)).contentType(MediaType.APPLICATION_JSON).content(report))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/reports").with(login(seller)).contentType(MediaType.APPLICATION_JSON).content(report))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("이미 사용 중인 값입니다. 입력한 값을 다시 확인해 주세요."));
    }

    private User saveUser(String name) {
        return userRepository.save(User.builder()
                .email(name + "@example.com").username(name).role(UserRole.STUDENT).studentVerified(true).build());
    }

    private SalePost createPost(String content) throws Exception {
        String request = """
                {"bookTitle":"책","author":"저자","publisher":"출판사","originalPrice":1000,
                 "postTitle":"제목","postContent":"%s","price":500,
                 "writingCondition":"HIGH","tearCondition":"HIGH","waterCondition":"HIGH",
                 "oncampusPlaceCode":"A","offcampusStationCode":"B"}""".formatted(content);
        mvc.perform(multipart("/api/posts/custom")
                        .file(new MockMultipartFile("request", "", MediaType.APPLICATION_JSON_VALUE,
                                request.getBytes(StandardCharsets.UTF_8)))
                        .with(login(seller)))
                .andExpect(status().isCreated());
        return salePostRepository.findAll().getFirst();
    }

    private static RequestPostProcessor login(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new LoginUserDTO(user.getId(), user.getEmail()), null, AuthorityUtils.createAuthorityList("ROLE_STUDENT")));
    }
}
