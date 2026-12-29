package com.hongik.books;

import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.common.exception.ModerationException;
import com.hongik.books.domain.book.domain.Book;
import com.hongik.books.domain.book.repository.BookRepository;
import com.hongik.books.domain.chat.domain.ChatRoom;
import com.hongik.books.domain.chat.repository.ChatMessageRepository;
import com.hongik.books.domain.chat.repository.ChatRoomRepository;
import com.hongik.books.domain.post.domain.Condition;
import com.hongik.books.domain.post.domain.SalePost;
import com.hongik.books.domain.post.repository.SalePostRepository;
import com.hongik.books.domain.user.domain.DeactivatedUser;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.DeactivatedUserRepository;
import com.hongik.books.domain.user.repository.UserRepository;
import com.hongik.books.moderation.ModerationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 실시간 채팅(STOMP)이 연결한 회원을 쿠키의 JWT로 확인하고, 방 참가자만 구독·전송하게 하는지 확인한다(SEC-04, #101).
 * 실제 서버에 WebSocket으로 연결하므로 롤백할 수 없다. 저장한 행은 테스트마다 지운다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class ChatStompAccessTest {

    private static final String SEND = "/pub/chat.sendMessage";
    private static final String BLOCKED_TEXT = "차단할 말";

    @Autowired UserRepository userRepository;
    @Autowired DeactivatedUserRepository deactivatedUserRepository;
    @Autowired BookRepository bookRepository;
    @Autowired SalePostRepository salePostRepository;
    @Autowired ChatRoomRepository chatRoomRepository;
    @Autowired ChatMessageRepository chatMessageRepository;
    @Autowired SimpMessagingTemplate template;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Value("${jwt.secret}") String secret;
    @Value("${local.server.port}") int port;

    @MockitoBean JwtTokenRedisRepository jwtTokenRedisRepository;
    @MockitoBean ModerationService moderationService;

    final List<Client> clients = new ArrayList<>();
    User seller;
    User buyer;
    User stranger;
    Book book;
    SalePost salePost;
    ChatRoom room;

    @BeforeEach
    void setUp() {
        seller = saveStudent("stomp-seller");
        buyer = saveStudent("stomp-buyer");
        stranger = saveStudent("stomp-stranger");
        book = bookRepository.save(Book.builder()
                .title("자료구조")
                .author("홍길동")
                .publisher("홍익출판")
                .isCustom(true)
                .build());
        salePost = salePostRepository.save(SalePost.builder()
                .seller(seller)
                .book(book)
                .postTitle("자료구조 팝니다")
                .postContent("깨끗해요")
                .price(10000)
                .status(SalePost.SaleStatus.FOR_SALE)
                .writingCondition(Condition.HIGH)
                .tearCondition(Condition.HIGH)
                .waterCondition(Condition.HIGH)
                .negotiable(false)
                .oncampusPlaceCode("A")
                .offcampusStationCode("HONGIK")
                .build());
        room = chatRoomRepository.save(ChatRoom.builder()
                .salePost(salePost)
                .buyer(buyer)
                .seller(seller)
                .userAId(seller.getId())
                .userBId(buyer.getId())
                .build());
    }

    @AfterEach
    void tearDown() {
        clients.forEach(Client::close);
        chatMessageRepository.deleteAll();
        chatRoomRepository.deleteById(room.getId());
        salePostRepository.deleteById(salePost.getId());
        bookRepository.deleteById(book.getId());
        deactivatedUserRepository.deleteAll();
        userRepository.deleteAllById(List.of(seller.getId(), buyer.getId(), stranger.getId()));
    }

    @Test
    void 토큰이_없으면_연결할_수_없다() {
        assertConnectRejected(null);
    }

    @Test
    void 다른_키로_서명한_토큰으로_연결할_수_없다() {
        assertConnectRejected(token("another-secret-key-that-is-long-enough-for-hmac-sha", Instant.now().plusSeconds(3600)));
    }

    @Test
    void 만료된_토큰으로_연결할_수_없다() {
        assertConnectRejected(token(secret, Instant.now().minusSeconds(60)));
    }

    @Test
    void refresh_토큰으로_연결할_수_없다() {
        assertConnectRejected(jwtTokenProvider.createRefreshToken(buyer.getId()));
    }

    @Test
    void 로그아웃한_토큰으로_연결할_수_없다(CapturedOutput output) {
        String loggedOut = jwtTokenProvider.createAccessToken(buyer.getId());
        when(jwtTokenRedisRepository.hasKey(loggedOut)).thenReturn(true);

        assertConnectRejected(loggedOut);
        assertThat(output).doesNotContain(loggedOut);
    }

    @Test
    void 탈퇴한_회원의_토큰으로_연결할_수_없다() {
        deactivatedUserRepository.save(DeactivatedUser.builder()
                .userId(buyer.getId())
                .deactivatedAt(LocalDateTime.now())
                .build());

        assertConnectRejected(jwtTokenProvider.createAccessToken(buyer.getId()));
    }

    @Test
    void 참가자끼리_메시지를_주고받는다() throws Exception {
        Client sellerClient = connect(seller).joinRoom();
        Client buyerClient = connect(buyer).joinRoom();

        buyerClient.send(SEND, "{\"roomId\":%d,\"message\":\"안녕하세요\"}".formatted(room.getId()));

        assertThat(sellerClient.receive()).contains("안녕하세요").contains("\"senderId\":" + buyer.getId());
        assertThat(buyerClient.receive()).contains("안녕하세요");

        sellerClient.send(SEND, "{\"roomId\":%d,\"message\":\"반가워요\"}".formatted(room.getId()));

        assertThat(buyerClient.receive()).contains("반가워요")
                .contains("\"senderId\":" + seller.getId())
                .contains("\"receiverId\":" + buyer.getId());
        assertThat(chatMessageRepository.count()).isEqualTo(2);
    }

    @Test
    void 발신자와_수신자와_판매글을_요청_값으로_바꿀_수_없다() throws Exception {
        Client buyerClient = connect(buyer).joinRoom();

        buyerClient.send(SEND, "{\"roomId\":%d,\"salePostId\":%d,\"senderId\":%d,\"receiverId\":%d,\"message\":\"사칭\"}"
                .formatted(room.getId(), -1, seller.getId(), stranger.getId()));

        assertThat(buyerClient.receive())
                .contains("\"senderId\":" + buyer.getId())
                .contains("\"receiverId\":" + seller.getId())
                .contains("\"salePostId\":" + salePost.getId());
    }

    @Test
    void 참가자가_아니면_메시지를_보낼_수_없다() throws Exception {
        Client buyerClient = connect(buyer).joinRoom();

        connect(stranger).send(SEND, "{\"roomId\":%d,\"salePostId\":%d,\"senderId\":%d,\"receiverId\":%d,\"message\":\"끼어들기\"}"
                .formatted(room.getId(), salePost.getId(), stranger.getId(), seller.getId()));

        assertThat(buyerClient.receiveOrNull()).isNull();
        assertThat(chatMessageRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/sub/chat/room/{roomId}", "/sub/chat/room/*", "/sub/**", "/queue/**", "/user/queue/other"})
    void 참가자가_아니면_구독할_수_없다(String destination) throws Exception {
        Client client = connect(stranger);

        client.subscribe(destination.replace("{roomId}", room.getId().toString()));

        assertThat(client.rejected()).isTrue();
    }

    @Test
    void 참가자도_여러_방을_한꺼번에_구독할_수_없다() throws Exception {
        Client client = connect(buyer);

        client.subscribe("/sub/chat/room/*");

        assertThat(client.rejected()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/sub/chat/room/{roomId}", "/user/{sellerId}/queue/chat-errors", "/queue/chat-errors"})
    void 서버를_거치지_않고_구독자에게_직접_보낼_수_없다(String destination) throws Exception {
        Client sellerClient = connect(seller).joinRoom();
        Client buyerClient = connect(buyer);

        buyerClient.send(destination
                .replace("{roomId}", room.getId().toString())
                .replace("{sellerId}", seller.getId().toString()), "{\"message\":\"직접 전송\"}");

        assertThat(buyerClient.rejected()).isTrue();
        assertThat(sellerClient.receiveOrNull()).isNull();
    }

    @Test
    void 차단한_메시지는_보낸_사람에게만_알린다() throws Exception {
        when(moderationService.checkOrThrow(eq(BLOCKED_TEXT), any(), any())).thenThrow(new ModerationException(
                "부적절한 표현이 감지되었습니다.", "message", "CERTAIN", 0.9, 0.1, null, BLOCKED_TEXT, List.of()));
        Client sellerClient = connect(seller).joinRoom();
        sellerClient.subscribe("/user/queue/chat-errors");
        Client buyerClient = connect(buyer).joinRoom();
        buyerClient.subscribe("/user/queue/chat-errors");
        // 사용자 큐는 구독이 끝난 시점을 알 수 없어서 안내를 받을 때까지 다시 보낸다
        String received = null;
        for (int i = 0; i < 20 && received == null; i++) {
            buyerClient.send(SEND, "{\"roomId\":%d,\"message\":\"%s\"}".formatted(room.getId(), BLOCKED_TEXT));
            received = buyerClient.received.poll(250, TimeUnit.MILLISECONDS);
        }

        assertThat(received).contains("부적절한 표현이 감지되었습니다.").contains(BLOCKED_TEXT);
        assertThat(sellerClient.receiveOrNull()).isNull();
        assertThat(chatMessageRepository.count()).isZero();
    }

    private void assertConnectRejected(String token) {
        assertThatThrownBy(() -> connect(token)).isInstanceOf(ExecutionException.class);
    }

    private Client connect(User user) throws Exception {
        return connect(jwtTokenProvider.createAccessToken(user.getId()));
    }

    private Client connect(String token) throws Exception {
        Client client = new Client();
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        if (token != null) {
            handshake.add(HttpHeaders.COOKIE, "access_token=" + token);
        }
        client.session = new WebSocketStompClient(new StandardWebSocketClient())
                .connectAsync("ws://localhost:" + port + "/ws-stomp/websocket", handshake, new StompHeaders(), client)
                .get(5, TimeUnit.SECONDS);
        clients.add(client);
        return client;
    }

    private User saveStudent(String name) {
        return userRepository.save(User.builder()
                .email(name + "@example.com")
                .username(name)
                .role(UserRole.STUDENT)
                .studentVerified(true)
                .build());
    }

    private String token(String key, Instant expiration) {
        return Jwts.builder()
                .subject(buyer.getId().toString())
                .claim("type", "access")
                .expiration(Date.from(expiration))
                .signWith(Keys.hmacShaKeyFor(key.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private class Client extends StompSessionHandlerAdapter {
        final BlockingQueue<String> received = new LinkedBlockingQueue<>();
        final BlockingQueue<Boolean> closed = new LinkedBlockingQueue<>();
        StompSession session;

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleTransportError(StompSession session, Throwable exception) {
            closed.add(true);
        }

        void subscribe(String destination) {
            session.subscribe(destination, new StompSessionHandlerAdapter() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return byte[].class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    received.add(new String((byte[]) payload, StandardCharsets.UTF_8));
                }
            });
        }

        // 브로커가 구독을 등록할 때까지 기다린다
        Client joinRoom() throws InterruptedException {
            String destination = "/sub/chat/room/" + room.getId();
            subscribe(destination);
            boolean ready = false;
            for (int i = 0; i < 50 && !ready; i++) {
                template.convertAndSend(destination, "ready");
                ready = received.poll(100, TimeUnit.MILLISECONDS) != null;
            }
            assertThat(ready).isTrue();
            Thread.sleep(100);
            clients.forEach(client -> client.received.clear());
            received.clear();
            return this;
        }

        void send(String destination, String json) {
            session.send(destination, json.getBytes(StandardCharsets.UTF_8));
        }

        String receive() throws InterruptedException {
            return received.poll(3, TimeUnit.SECONDS);
        }

        String receiveOrNull() throws InterruptedException {
            return received.poll(700, TimeUnit.MILLISECONDS);
        }

        boolean rejected() throws InterruptedException {
            return closed.poll(1500, TimeUnit.MILLISECONDS) != null;
        }

        void close() {
            if (session.isConnected()) {
                session.disconnect();
            }
        }
    }
}
