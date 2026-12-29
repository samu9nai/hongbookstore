package com.hongik.books.auth.jwt;

import com.hongik.books.auth.dto.LoginUserDTO;
import com.hongik.books.domain.user.domain.CustomUserDetails;
import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.repository.UserRepository;
import com.hongik.books.security.oauth.util.CookieUtils;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// JWT 토큰을 사용해 인증을 처리하는 필터
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    private static final String AUTH_PATH = "/api/auth/";

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtTokenRedisRepository jwtTokenRedisRepository;
    private final UserRepository userRepository;

    // 재발급과 로그아웃은 쿠키의 토큰을 직접 확인한다. 탈퇴한 회원도 로그아웃해 쿠키를 지울 수 있어야 한다
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + AUTH_PATH);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // JWT 토큰 추출
        final String token = CookieUtils.getCookie(request, AuthCookies.ACCESS_TOKEN)
                .map(Cookie::getValue)
                .orElse(null);

        try {
            // JWT 토큰 추출
            // 블랙리스트에 있는 토큰은 없는 것으로 본다. 쿠키는 로그인 화면으로 이동할 때도 붙으므로 여기서 거절하면 다시 로그인할 수 없다
            if (token != null && jwtTokenProvider.validateAccessToken(token) && !jwtTokenRedisRepository.hasKey(token)) {
                // 토큰에서 사용자 ID (Primary Key)를 직접 추출
                Long userId = jwtTokenProvider.getUserIdFromToken(token); // (❗️ JwtTokenProvider에 이 메서드 추가 필요)

                // ID를 사용하여 데이터베이스에서 사용자 정보를 직접 조회
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new UsernameNotFoundException("해당 ID의 사용자를 찾을 수 없습니다: " + userId));

                // 조회된 User 엔티티로 인증 객체 생성
                CustomUserDetails userDetails = new CustomUserDetails(user);

                // 인증 객체 생성
                // LoginUserDTO 에는 사용자의 고유 ID와 식별 가능한 정보(예: 이메일)
                LoginUserDTO loginUser = new LoginUserDTO(userDetails.getUser().getId(), userDetails.getUser().getEmail());
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        loginUser, null, userDetails.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                // SecurityContext에 인증 객체 설정
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (ExpiredJwtException e) {
            // 액세스 토큰 만료 시 리프레시 토큰으로 재발급 로직
            logger.warn("만료된 JWT 토큰입니다.", e);
        } catch (Exception e) {
            logger.error("JWT 필터에서 오류가 발생했습니다.", e);
            SecurityContextHolder.clearContext();
        }

        // 다음 필터로 요청 전달
        filterChain.doFilter(request, response);
    }
}
