package com.hongik.books.auth.service;

import com.hongik.books.auth.jwt.AuthTokens;
import com.hongik.books.auth.jwt.JwtTokenProvider;
import com.hongik.books.auth.jwt.JwtTokenRedisRepository;
import com.hongik.books.domain.user.repository.DeactivatedUserRepository;
import com.hongik.books.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;


@Service
@RequiredArgsConstructor
public class AuthService {
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtTokenRedisRepository jwtTokenRedisRepository;
    private final UserRepository userRepository;
    private final DeactivatedUserRepository deactivatedUserRepository;

    public AuthTokens issueTokens(Long userId) {
        return new AuthTokens(jwtTokenProvider.createAccessToken(userId), jwtTokenProvider.createRefreshToken(userId));
    }

    /**
     * refresh 토큰을 폐기하고 새 토큰을 만든다. 쓸 수 없는 토큰이면 빈 값을 돌려준다.
     */
    public Optional<AuthTokens> refresh(String refreshToken) {
        if (!jwtTokenProvider.validateRefreshToken(refreshToken)) {
            return Optional.empty();
        }
        Long userId = jwtTokenProvider.getUserIdFromToken(refreshToken);
        if (!userRepository.existsById(userId) || deactivatedUserRepository.existsByUserId(userId)) {
            return Optional.empty();
        }
        // 같은 토큰으로 동시에 요청해도 하나만 성공한다
        if (!jwtTokenRedisRepository.setIfAbsent(refreshToken, "used", jwtTokenProvider.getExpiration(refreshToken))) {
            return Optional.empty();
        }
        return Optional.of(issueTokens(userId));
    }

    /**
     * 남은 유효 시간 동안 두 토큰을 Redis 블랙리스트에 둔다. 없거나 이미 쓸 수 없는 토큰은 건너뛴다.
     */
    public void logout(String accessToken, String refreshToken) {
        if (jwtTokenProvider.validateAccessToken(accessToken)) {
            revoke(accessToken);
        }
        if (jwtTokenProvider.validateRefreshToken(refreshToken)) {
            revoke(refreshToken);
        }
    }

    private void revoke(String token) {
        jwtTokenRedisRepository.setIfAbsent(token, "logout", jwtTokenProvider.getExpiration(token));
    }
}
