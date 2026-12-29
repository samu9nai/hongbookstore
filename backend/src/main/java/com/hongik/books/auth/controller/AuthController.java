package com.hongik.books.auth.controller;

import com.hongik.books.auth.jwt.AuthCookies;
import com.hongik.books.auth.jwt.AuthTokens;
import com.hongik.books.auth.service.AuthService;
import com.hongik.books.common.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final AuthCookies authCookies;

    /**
     * refresh 토큰으로 두 토큰을 다시 발급한다. 쓸 수 없는 토큰이면 쿠키를 지우고 401을 돌려준다.
     */
    @PostMapping("/refresh")
    public ResponseEntity<Void> refresh(
            @CookieValue(name = AuthCookies.REFRESH_TOKEN, required = false) String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        Optional<AuthTokens> tokens = authService.refresh(refreshToken);
        if (tokens.isEmpty()) {
            authCookies.clear(request, response);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authCookies.write(request, response, tokens.get());
        return ResponseEntity.noContent().build();
    }

    /**
     * 두 토큰을 폐기하고 쿠키를 지운다. 토큰이 이미 만료됐어도 성공한다.
     */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = AuthCookies.ACCESS_TOKEN, required = false) String accessToken,
            @CookieValue(name = AuthCookies.REFRESH_TOKEN, required = false) String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        authService.logout(accessToken, refreshToken);
        authCookies.clear(request, response);
        return ResponseEntity.ok(new ApiResponse<>(true, "성공적으로 로그아웃되었습니다.", null));
    }
}
