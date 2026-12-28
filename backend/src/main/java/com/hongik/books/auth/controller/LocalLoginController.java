package com.hongik.books.auth.controller;

import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import com.hongik.books.security.oauth.CustomOAuth2User;
import com.hongik.books.security.oauth.handler.OAuth2LoginSuccessHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 소셜 로그인 키 없이 테스트 회원으로 로그인하는 개발용 API(OPS-12).
 * 비밀번호를 확인하지 않으므로 local 프로필에서만 켠다. prod와 함께 켜도 만들지 않는다.
 * 토큰은 소셜 로그인과 같은 성공 처리 코드로 넘긴다.
 */
@Profile("local & !prod")
@RestController
@RequestMapping("/api/auth/local-login")
@RequiredArgsConstructor
public class LocalLoginController {
    public static final String EMAIL_DOMAIN = "@local.test";
    // 주소에 쓰는 이름 → 닉네임
    private static final Map<String, String> ACCOUNTS = Map.of(
            "seller", "로컬판매자",
            "buyer", "로컬구매자");

    private final UserRepository userRepository;
    private final OAuth2LoginSuccessHandler loginSuccessHandler;

    @GetMapping("/{account}")
    public void login(@PathVariable String account,
                      HttpServletRequest request,
                      HttpServletResponse response) throws IOException {
        String username = ACCOUNTS.get(account);
        if (username == null) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }

        String email = account + EMAIL_DOMAIN;
        User user = userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(User.builder()
                        .email(email)
                        .username(username)
                        .role(UserRole.STUDENT)
                        .studentVerified(true)
                        .build()));

        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(user.getRoleKey()));
        CustomOAuth2User principal = new CustomOAuth2User(authorities, Map.of("email", email), "email", user);
        loginSuccessHandler.onAuthenticationSuccess(request, response,
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
