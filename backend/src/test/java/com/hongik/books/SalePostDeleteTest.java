package com.hongik.books;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.common.util.ImageStorage;
import com.hongik.books.domain.book.domain.Book;
import com.hongik.books.domain.book.repository.BookRepository;
import com.hongik.books.domain.chat.domain.ChatMessage;
import com.hongik.books.domain.chat.domain.ChatRoom;
import com.hongik.books.domain.chat.repository.ChatMessageRepository;
import com.hongik.books.domain.chat.repository.ChatReservationRepository;
import com.hongik.books.domain.chat.repository.ChatRoomRepository;
import com.hongik.books.domain.post.domain.Condition;
import com.hongik.books.domain.post.domain.PostImage;
import com.hongik.books.domain.post.domain.SalePost;
import com.hongik.books.domain.post.repository.PostLikeRepository;
import com.hongik.books.domain.post.repository.RecentlyViewedPostRepository;
import com.hongik.books.domain.post.repository.SalePostRepository;
import com.hongik.books.domain.post.service.SalePostService;
import com.hongik.books.domain.report.repository.ReportRepository;
import com.hongik.books.domain.review.peer.repository.PeerReviewRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 다른 기록이 참조하는 판매글을 삭제하면 숨기고, 채팅과 거래 기록은 남기는지 실제 MySQL의 외래키로 확인한다(BE-16, #129). */
@MySqlTest
class SalePostDeleteTest {

    private static final String IMAGE_URL = "/uploads/post-images/book.png";

    @Autowired WebApplicationContext context;
    @Autowired TransactionTemplate transaction;
    @Autowired SalePostService salePostService;
    @Autowired UserRepository userRepository;
    @Autowired BookRepository bookRepository;
    @Autowired SalePostRepository salePostRepository;
    @Autowired PostLikeRepository postLikeRepository;
    @Autowired RecentlyViewedPostRepository recentlyViewedPostRepository;
    @Autowired ChatRoomRepository chatRoomRepository;
    @Autowired ChatMessageRepository chatMessageRepository;
    @Autowired ChatReservationRepository chatReservationRepository;
    @Autowired PeerReviewRepository peerReviewRepository;
    @Autowired ReportRepository reportRepository;

    @MockitoBean ImageStorage imageStorage;

    MockMvc mvc;
    User seller;
    User buyer;
    Long postId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        seller = saveUser("seller");
        buyer = saveUser("buyer");
        Book book = bookRepository.save(Book.builder().title("자료구조").author("저자").publisher("출판사").isCustom(true).build());
        SalePost post = SalePost.builder()
                .seller(seller).book(book).postTitle("자료구조 팝니다").postContent("깨끗해요").price(10000)
                .status(SalePost.SaleStatus.FOR_SALE)
                .writingCondition(Condition.HIGH).tearCondition(Condition.HIGH).waterCondition(Condition.HIGH)
                .oncampusPlaceCode("A").offcampusStationCode("HONGIK").build();
        post.addPostImage(PostImage.builder().salePost(post).imageUrl(IMAGE_URL).build());
        postId = salePostRepository.save(post).getId();
    }

    @AfterEach
    void 저장한_데이터를_지운다() {
        peerReviewRepository.deleteAll();
        reportRepository.deleteAll();
        chatReservationRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatRoomRepository.deleteAll();
        postLikeRepository.deleteAll();
        recentlyViewedPostRepository.deleteAll();
        salePostRepository.deleteAll();
        bookRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 찜과_조회_기록과_신고가_있는_판매글을_삭제하면_모든_목록에서_사라진다() throws Exception {
        mvc.perform(post("/api/posts/{id}/like", postId).with(login(buyer))).andExpect(status().isOk());
        mvc.perform(get("/api/posts/{id}", postId).with(login(buyer))).andExpect(status().isOk());
        mvc.perform(json(post("/api/reports"), buyer, "{\"type\":\"SALE_POST\",\"targetId\":%d,\"reason\":\"SPAM\"}".formatted(postId)))
                .andExpect(status().isCreated());
        // 삭제하기 전에는 다섯 목록에 모두 나온다
        expectListSizes(1);

        deletePost();

        expectListSizes(0);
        mvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/posts/{id}/like", postId).with(login(buyer))).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/posts/{id}", postId).with(login(seller))).andExpect(status().isBadRequest());
    }

    @Test
    void 판매글을_삭제해도_진행_중인_거래를_완료하고_후기를_쓴다() throws Exception {
        ChatRoom room = saveRoomWithMessage();
        String reservations = "/api/chat/rooms/" + room.getId() + "/reservation";
        mvc.perform(json(post(reservations), buyer, reservation())).andExpect(status().isCreated());
        Long reservationId = chatReservationRepository.findAll().getFirst().getId();
        mvc.perform(patch(reservations + "/{id}/accept", reservationId).with(login(seller))).andExpect(status().isOk());

        deletePost();

        mvc.perform(get("/api/chat/rooms/me").with(login(buyer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookTitle").value("자료구조 팝니다"));
        mvc.perform(get("/api/chat/room/{id}/messages", room.getId()).with(login(buyer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(patch(reservations + "/{id}/complete", reservationId).with(login(seller))).andExpect(status().isOk());
        mvc.perform(json(patch("/api/posts/{id}/status", postId), seller,
                "{\"status\":\"SOLD_OUT\",\"buyerId\":%d}".formatted(buyer.getId()))).andExpect(status().isOk());
        mvc.perform(json(post("/api/peer-reviews").param("role", "SELLER"), buyer,
                "{\"postId\":%d,\"ratingLabel\":\"GOOD\",\"ratingScore\":4.5}".formatted(postId)))
                .andExpect(status().is2xxSuccessful());
        assertThat(peerReviewRepository.count()).isEqualTo(1);
    }

    @Test
    void 삭제한_판매글로_새_채팅방과_예약을_만들_수_없다() throws Exception {
        ChatRoom room = saveRoomWithMessage();
        User other = saveUser("other");

        deletePost();

        mvc.perform(post("/api/chat/rooms").param("salePostId", postId.toString()).with(login(other)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/chat/rooms/{id}/reservation", room.getId()), buyer, reservation()))
                .andExpect(status().isBadRequest());
        // 이미 있던 채팅방은 다시 열 수 있다
        mvc.perform(post("/api/chat/rooms").param("salePostId", postId.toString()).with(login(buyer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(room.getId()));
        assertThat(chatRoomRepository.count()).isEqualTo(1);
        assertThat(chatReservationRepository.count()).isZero();
    }

    @Test
    void 삭제한_판매글은_수정하거나_사진을_추가할_수_없다() throws Exception {
        when(imageStorage.uploadImage(any(), any())).thenReturn("/uploads/post-images/new.png");
        // 삭제하기 전에는 같은 요청이 성공한다
        mvc.perform(editPost()).andExpect(status().isOk());
        mvc.perform(addImage()).andExpect(status().isOk());

        deletePost();

        mvc.perform(editPost()).andExpect(status().isBadRequest());
        mvc.perform(addImage()).andExpect(status().isBadRequest());
        assertThat(imageUrlCount()).isZero();
    }

    @Test
    void 삭제를_저장한_뒤에만_사진_파일을_지운다() {
        transaction.executeWithoutResult(tx -> {
            salePostService.deleteSalePost(postId, seller.getId());
            tx.setRollbackOnly();
        });
        verify(imageStorage, never()).deleteImage(any());
        assertThat(imageUrlCount()).isEqualTo(1);

        salePostService.deleteSalePost(postId, seller.getId());

        verify(imageStorage).deleteImage(IMAGE_URL);
        assertThat(imageUrlCount()).isZero();
    }

    @Test
    void 신고된_판매글을_삭제하면_사진을_남기고_관리자에게만_보여_준다() throws Exception {
        mvc.perform(json(post("/api/reports"), buyer, "{\"type\":\"SALE_POST\",\"targetId\":%d,\"reason\":\"FRAUD\"}".formatted(postId)))
                .andExpect(status().isCreated());

        deletePost();

        verify(imageStorage, never()).deleteImage(any());
        mvc.perform(get("/api/posts/{id}", postId).with(login(seller, "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postContent").value("깨끗해요"))
                .andExpect(jsonPath("$.postImageUrls[0]").value(IMAGE_URL));
        for (User member : new User[]{seller, buyer}) {
            mvc.perform(get("/api/posts/{id}", postId).with(login(member))).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isBadRequest());
    }

    @Test
    void 판매자가_아니면_삭제할_수_없다() throws Exception {
        mvc.perform(delete("/api/posts/{id}", postId).with(login(buyer))).andExpect(status().isForbidden());

        verify(imageStorage, never()).deleteImage(any());
        mvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isOk());
    }

    private void expectListSizes(int size) throws Exception {
        mvc.perform(get("/api/posts").param("sort", "createdAt,desc")).andExpect(jsonPath("$.content", hasSize(size)));
        mvc.perform(get("/api/posts/seller/{id}", seller.getId())).andExpect(jsonPath("$", hasSize(size)));
        mvc.perform(get("/api/my/posts").with(login(seller))).andExpect(jsonPath("$", hasSize(size)));
        mvc.perform(get("/api/my/likes").with(login(buyer))).andExpect(jsonPath("$", hasSize(size)));
        for (String limit : new String[]{"5", "10"}) {
            mvc.perform(get("/api/posts/recent").param("limit", limit).with(login(buyer))).andExpect(jsonPath("$", hasSize(size)));
        }
    }

    private void deletePost() throws Exception {
        mvc.perform(delete("/api/posts/{id}", postId).with(login(seller))).andExpect(status().isNoContent());
    }

    private MockHttpServletRequestBuilder editPost() {
        return json(patch("/api/posts/{id}", postId), seller, """
                {"postTitle":"새 제목","postContent":"새 본문","price":5000,
                 "writingCondition":"HIGH","tearCondition":"HIGH","waterCondition":"HIGH"}""");
    }

    private RequestBuilder addImage() {
        return multipart("/api/posts/{id}/images", postId)
                .file(new MockMultipartFile("images", "new.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1}))
                .with(login(seller));
    }

    private Integer imageUrlCount() {
        return transaction.execute(tx -> salePostRepository.findById(postId).orElseThrow().getPostImages().size());
    }

    private ChatRoom saveRoomWithMessage() {
        SalePost post = salePostRepository.findById(postId).orElseThrow();
        ChatRoom room = chatRoomRepository.save(ChatRoom.builder().salePost(post).seller(seller).buyer(buyer).build());
        chatMessageRepository.save(ChatMessage.builder()
                .chatRoom(room).salePost(post).sender(buyer).receiver(seller).message("안녕하세요").build());
        return room;
    }

    private static String reservation() {
        return "{\"meetType\":\"on\",\"placeLabel\":\"T동\",\"reservedAt\":\"2027-01-02T15:00:00\",\"oncampusPlaceCode\":\"T\"}";
    }

    private User saveUser(String name) {
        return userRepository.save(User.builder()
                .email(name + "@example.com").username(name).role(UserRole.STUDENT).studentVerified(true).build());
    }

    private static MockHttpServletRequestBuilder json(
            MockHttpServletRequestBuilder request, User user, String body) {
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
