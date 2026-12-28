package com.hongik.books.auth.jwt;

import com.hongik.books.domain.chat.repository.ChatRoomRepository;
import com.hongik.books.domain.user.repository.DeactivatedUserRepository;
import com.hongik.books.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 클라이언트가 보내는 STOMP 프레임을 검사한다. 예외를 던지면 서버가 ERROR 프레임을 보내고 연결을 끊는다.
 * 연결한 회원의 Principal 이름은 회원 ID다.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final Pattern CHAT_ROOM = Pattern.compile("/sub/chat/room/(\\d{1,18})");
    private static final String CHAT_ERRORS = "/user/queue/chat-errors";
    private static final String SEND_MESSAGE = "/pub/chat.sendMessage";

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtTokenRedisRepository jwtTokenRedisRepository;
    private final UserRepository userRepository;
    private final DeactivatedUserRepository deactivatedUserRepository;
    private final ChatRoomRepository chatRoomRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        SimpMessageType type = accessor.getMessageType();
        if (type == SimpMessageType.CONNECT) {
            accessor.setUser(authenticate(accessor));
        } else if (type == SimpMessageType.SUBSCRIBE) {
            checkSubscribe(accessor.getUser(), accessor.getDestination());
        } else if (type == SimpMessageType.MESSAGE) {
            checkSend(accessor.getUser(), accessor.getDestination());
        }
        return message;
    }

    private Principal authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new SecurityException("로그인이 필요합니다.");
        }
        String token = header.substring(7).trim();
        if (!jwtTokenProvider.validateAccessToken(token) || jwtTokenRedisRepository.hasKey(token)) {
            throw new SecurityException("사용할 수 없는 토큰입니다.");
        }
        Long userId = jwtTokenProvider.getUserIdFromToken(token);
        if (!userRepository.existsById(userId) || deactivatedUserRepository.existsByUserId(userId)) {
            throw new SecurityException("사용할 수 없는 계정입니다.");
        }
        return userId::toString;
    }

    private void checkSubscribe(Principal user, String destination) {
        if (user == null || destination == null) {
            throw new SecurityException("구독할 수 없습니다.");
        }
        if (destination.equals(CHAT_ERRORS)) {
            return;
        }
        Matcher room = CHAT_ROOM.matcher(destination);
        if (!room.matches() || !isParticipant(Long.valueOf(room.group(1)), Long.valueOf(user.getName()))) {
            throw new SecurityException("채팅방 참가자만 구독할 수 있습니다.");
        }
    }

    // 브로커 주소(/sub, /queue, /user)로 바로 보내면 서버의 검사와 저장을 건너뛴다
    private void checkSend(Principal user, String destination) {
        if (user == null || !SEND_MESSAGE.equals(destination)) {
            throw new SecurityException("메시지를 보낼 수 없습니다.");
        }
    }

    private boolean isParticipant(Long roomId, Long userId) {
        return chatRoomRepository.findById(roomId)
                .filter(room -> room.isParticipant(userId))
                .isPresent();
    }
}
