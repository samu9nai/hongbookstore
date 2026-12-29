package com.hongik.books;

import com.hongik.books.domain.user.domain.User;
import com.hongik.books.domain.user.domain.UserRole;
import com.hongik.books.domain.user.repository.UserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Flyway가 빈 MySQL에 만든 테이블이 엔티티와 맞고, 유일성 제약이 동시 요청을 막는지 확인한다(OPS-01, OPS-13, #120). */
@MySqlTest
class FlywayMigrationTest {

    private static final String EMAIL = "same@example.com";

    @Autowired
    private Flyway flyway;

    @Autowired
    private UserRepository userRepository;

    @AfterEach
    void 저장한_회원을_지운다() {
        userRepository.deleteAll();
    }

    @Test
    void 빈_MySQL에_모든_마이그레이션을_적용하고_엔티티_검증을_통과한다() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void 같은_이메일로_동시에_가입하면_한_명만_저장한다() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<Callable<Boolean>> signUps = List.of(
                () -> signUp("first", barrier),
                () -> signUp("second", barrier));

        int saved = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (Future<Boolean> result : executor.invokeAll(signUps)) {
                if (result.get()) saved++;
            }
        }

        assertThat(saved).isEqualTo(1);
        assertThat(userRepository.count()).isEqualTo(1);
    }

    private boolean signUp(String username, CyclicBarrier barrier) throws Exception {
        User user = User.builder().email(EMAIL).username(username).role(UserRole.STUDENT).build();
        barrier.await(10, TimeUnit.SECONDS);
        try {
            userRepository.saveAndFlush(user);
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }
}
