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
 * 다른 API처럼 JwtAuthFilter가 쿠키의 토큰을 검사한다.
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
            // SecurityConfig가 이 경로를 열어 두므로 여기서 확인한다
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.debug("[SSE] subscribe userId={}", loginUser.id());
        return ResponseEntity.ok(notificationService.subscribe(loginUser.id()));
    }
}
