package com.hongik.books.domain.notification.controller;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.domain.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * EventSource는 Authorization 헤더를 붙일 수 없어서 토큰을 쿼리(?token=)로 보낸다.
 * JwtAuthFilter가 이 경로에서만 쿼리의 토큰을 읽어 다른 API와 같은 검사를 한다.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal LoginUserDTO loginUser) {
        if (loginUser == null) {
            // SecurityConfig의 인증 규칙에 맡기면 로그인 화면으로 302를 보내므로 여기서 401을 돌려준다
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.debug("[SSE] subscribe userId={}", loginUser.id());
        return ResponseEntity.ok(notificationService.subscribe(loginUser.id()));
    }
}
