package com.hongik.books;

import com.hongik.books.auth.controller.LocalLoginController;
import com.hongik.books.domain.user.repository.UserRepository;
import com.hongik.books.security.oauth.handler.OAuth2LoginSuccessHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 개발용 로그인이 local 프로필에서만 켜지는지 확인한다(OPS-12, #114).
 * 비밀번호 없이 로그인하는 API라서 다른 환경에 있으면 안 된다.
 */
class LocalLoginProfileTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(UserRepository.class, () -> mock(UserRepository.class))
            .withBean(OAuth2LoginSuccessHandler.class, () -> mock(OAuth2LoginSuccessHandler.class))
            .withUserConfiguration(LocalLoginController.class);

    @Test
    void local_프로필에서는_켜진다() {
        runner.withPropertyValues("spring.profiles.active=local")
                .run(context -> assertThat(context).hasSingleBean(LocalLoginController.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "dev", "test", "prod", "local,prod", "prod,local"})
    void 그_밖의_프로필에서는_꺼진다(String profiles) {
        runner.withPropertyValues("spring.profiles.active=" + profiles)
                .run(context -> assertThat(context).doesNotHaveBean(LocalLoginController.class));
    }
}
