package com.hongik.books.domain.user.controller;

import com.hongik.books.common.dto.ApiResponse;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.dto.PublicUserResponseDTO;
import com.hongik.books.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 일반 사용자 및 인증 관련 공용 기능을 담당하는 컨트롤러
 * (공개 프로필 조회, 이메일 인증 확인 등)
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Validated
public class UserController {
    private final UserService userService;

    /**
     * 특정 사용자의 공개 프로필 정보를 조회하는 API
     */
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<PublicUserResponseDTO>> getUser(@PathVariable Long userId) {
        ApiResponse<PublicUserResponseDTO> response = userService.getPublicUserById(userId);
        if (response.success()) {
            return ResponseEntity.ok().body(response);
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }

    /**
     * 사용자가 이메일에서 링크를 클릭했을 때, 토큰을 검증하는 API
     * 인증 필터가 요청마다 회원의 역할을 DB에서 읽으므로 로그인 토큰을 새로 만들지 않는다
     */
    @GetMapping("/verify-student/confirm")
    public ResponseEntity<ApiResponse<Void>> confirmVerification(@RequestParam("token") String token) {
        ApiResponse<User> verificationResponse = userService.confirmStudentVerification(token);

        if (!verificationResponse.success()) {
            // 인증 실패 시, 실패 응답을 그대로 전달
            return ResponseEntity.badRequest().body(new ApiResponse<>(false, verificationResponse.message(), null));
        }

        return ResponseEntity.ok(new ApiResponse<>(true, verificationResponse.message(), null));
    }
}
