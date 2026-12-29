package com.hongik.books;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 실제 MySQL에서 실행하는 테스트에 붙인다(OPS-13). Docker가 필요하다.
 * Flyway가 테이블을 만들고, 엔티티와 다르면 컨텍스트가 뜨지 않는다.
 * 동시 요청 테스트에는 @Transactional을 붙이지 않는다. 다른 스레드가 커밋 전 데이터를 볼 수 없다.
 * 컨테이너를 여러 테스트가 함께 쓰므로 저장한 데이터는 테스트가 직접 지운다.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@ActiveProfiles({"test", "mysql"})
@Import(MySqlContainerConfig.class)
@interface MySqlTest {
}
