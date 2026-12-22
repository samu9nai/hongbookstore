package com.hongik.books.domain.chat.controller;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.domain.chat.domain.ChatMessage;
import com.hongik.books.common.dto.ApiResponse;
import com.hongik.books.common.dto.ModerationErrorDTO;
import com.hongik.books.domain.chat.dto.ChatMessageRequest;
import com.hongik.books.domain.chat.dto.ChatMessageResponse;
import com.hongik.books.domain.chat.repository.ChatMessageRepository;
import com.hongik.books.domain.chat.repository.ChatRoomRepository;
import com.hongik.books.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import com.hongik.books.moderation.ModerationPolicyProperties;
import com.hongik.books.moderation.ModerationService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.stereotype.Controller;
import com.hongik.books.domain.notification.service.NotificationService;


import java.util.List;

@RequiredArgsConstructor
@Controller // REST와 STOMP를 모두 지원하려면 Controller 사용 (RestController X)
@RequestMapping("/api/chat")
public class ChatMessageController {

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate template;
    private final ChatRoomRepository chatRoomRepository; // ✅ 추가
    private final NotificationService notificationService; // SSE 알림
    private final com.hongik.books.moderation.toxic.ToxicFilterClient toxicFilterClient;
    private final ModerationService moderationService;
    private final ModerationPolicyProperties moderationPolicy;


    // 1. REST: 이전 메시지 조회
    @ResponseBody // Controller + ResponseBody로 REST 응답 지원
    @Transactional(readOnly = true) // ✅ 추가
    @GetMapping("/room/{roomId}/messages")
    public List<ChatMessageResponse> getMessages(@AuthenticationPrincipal LoginUserDTO loginUser,
                                                 @PathVariable Long roomId) {
        var room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 채팅방"));
        if (!room.isParticipant(loginUser.id())) {
            throw new SecurityException("채팅방 참가자만 볼 수 있습니다.");
        }
        List<ChatMessage> messages = chatMessageRepository.findAllByChatRoomIdOrderBySentAtAsc(roomId);
        return messages.stream().map(msg ->
                ChatMessageResponse.builder()
                        .messageId(msg.getId())
                        .salePostId(msg.getSalePost().getId())
                        .senderId(msg.getSender().getId())
                        .receiverId(msg.getReceiver().getId())
                        .message(msg.getMessage())
                        .isRead(msg.isRead())
                        .sentAt(msg.getSentAt())
                        .build()
        ).toList();
    }

    // 2. STOMP: 실시간 메시지 저장 및 전송
    @MessageMapping("/chat.sendMessage")
    public void sendMessage(ChatMessageRequest dto, java.security.Principal principal) {
        // StompAuthInterceptor가 연결할 때 회원 ID를 Principal 이름으로 넣는다
        Long senderId = Long.valueOf(principal.getName());
        var room = chatRoomRepository.findById(dto.getRoomId()).orElseThrow();
        if (!room.isParticipant(senderId)) {
            throw new SecurityException("채팅방 참가자만 보낼 수 있습니다.");
        }
        // 유해 표현 검사: 메시지 본문. 차단 시 현재 사용자에게 에러 전달 후 중단
        try {
            var mode = moderationPolicy.getChat().getMessage();
            moderationService.checkOrThrow(dto.getMessage(), mode, "message");
        } catch (com.hongik.books.common.exception.ModerationException ex) {
            var data = new ModerationErrorDTO(
                    ex.getField(),
                    ex.getPredictionLevel(),
                    ex.getMalicious(),
                    ex.getClean(),
                    ex.getReason(),
                    ex.getOffendingText() != null ? ex.getOffendingText() : dto.getMessage(),
                    ex.getFlaggedSegments()
            );
            var payload = new ApiResponse<>(false, ex.getMessage(), data);
            template.convertAndSendToUser(principal.getName(), "/queue/chat-errors", payload);
            return;
        }
        Long receiverId = senderId.equals(room.getBuyer().getId()) ? room.getSeller().getId() : room.getBuyer().getId();
        var salePost = room.getSalePost();
        var sender = userRepository.findById(senderId).orElseThrow();
        var receiver = userRepository.findById(receiverId).orElseThrow();

        ChatMessage chatMessage = ChatMessage.builder()
                .chatRoom(room)// ✅ 반드시 세팅
                .salePost(salePost)
                .sender(sender)
                .receiver(receiver)
                .message(dto.getMessage())
                .build();

        chatMessageRepository.save(chatMessage);

        // ✅ SSE 알림: 수신자에게 새 메시지 알림 전송
        try {
            notificationService.notifyChatMessage(
                    receiver.getId(),
                    room.getId(),
                    salePost.getId(),
                    sender.getEmail(), // 혹은 getUsername()/getNickname() 있으면 바꿔도 됨
                    dto.getMessage()
            );
        } catch (Exception ignore) {}

        // 메시지 저장 후, 구독자들에게 실시간 전달
        // ChatMessageResponse로 변환해서 내려주면 프론트 일관성 ↑
        ChatMessageResponse response = ChatMessageResponse.builder()
                .messageId(chatMessage.getId())
                .salePostId(salePost.getId())
                .senderId(sender.getId())
                .receiverId(receiver.getId())
                .message(chatMessage.getMessage())
                .isRead(chatMessage.isRead())
                .sentAt(chatMessage.getSentAt())
                .build();

        template.convertAndSend("/sub/chat/room/" + room.getId(), response);
    }
}
