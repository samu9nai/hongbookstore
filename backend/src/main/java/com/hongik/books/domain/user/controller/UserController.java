package com.hongik.books.domain.user.controller;

import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.common.dto.ApiResponse;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.dto.LoginResponseDTO;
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
    private final JwtTokenProvider jwtTokenProvider;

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
     * 사용자가 이메일에서 링크를 클릭했을 때, 토큰을 검증하고 새 JWT를 반환하는 API
     */
    @GetMapping("/verify-student/confirm")
    public ResponseEntity<ApiResponse<LoginResponseDTO>> confirmVerification(@RequestParam("token") String token) {
        // 1. 서비스 호출: DB에 역할 변경을 요청하고, 최신 User 정보를 받는다.
        ApiResponse<User> verificationResponse = userService.confirmStudentVerification(token);

        if (!verificationResponse.success()) {
            // 인증 실패 시, 실패 응답을 그대로 전달
            return ResponseEntity.badRequest().body(new ApiResponse<>(false, verificationResponse.message(), null));
        }

        // 2. 토큰 생성: 서비스로부터 받은 '최신' User 정보로 새 토큰을 만든다.
        User verifiedUser = verificationResponse.data();
        String newAccessToken = jwtTokenProvider.createAccessToken(verifiedUser.getId());
        String newRefreshToken = jwtTokenProvider.createRefreshToken(verifiedUser.getId());

        LoginResponseDTO newTokens = new LoginResponseDTO(newAccessToken, newRefreshToken);

        // 3. 최종 성공 응답: 새 토큰을 담아서 클라이언트에게 전달
        ApiResponse<LoginResponseDTO> finalResponse = new ApiResponse<>(
                true,
                verificationResponse.message(), // 서비스가 전달한 성공 메시지 사용
                newTokens
        );

        return ResponseEntity.ok(finalResponse);
    }
}
