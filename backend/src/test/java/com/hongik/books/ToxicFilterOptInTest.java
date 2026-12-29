package com.hongik.books;

import com.hongik.books.moderation.toxic.ToxicFilterClient;
import com.hongik.books.moderation.toxic.ToxicFilterConfig;
import com.hongik.books.moderation.toxic.ToxicFilterProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 검사 서버 주소를 설정한 경우에만 유해 표현 검사를 실행하는지 확인한다(MOD-07, #118).
 * application.yml을 읽어 기본 설정에 외부 주소가 다시 들어오는 경우를 잡는다.
 */
class ToxicFilterOptInTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withInitializer(ToxicFilterOptInTest::removeDotEnv)
            .withBean(WebClient.Builder.class, WebClient::builder)
            .withBean(ToxicFilterClient.class)
            .withUserConfiguration(ToxicFilterConfig.class);

    // 개발자의 backend/.env에 검사 서버 주소가 있어도 application.yml의 기본값을 검사한다
    private static void removeDotEnv(ConfigurableApplicationContext context) {
        MutablePropertySources sources = context.getEnvironment().getPropertySources();
        sources.stream()
                .map(PropertySource::getName)
                .filter(name -> name.contains("[.env]"))
                .toList()
                .forEach(sources::remove);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "dev", "local", "prod"})
    void 주소를_설정하지_않으면_검사하지_않는다(String profile) {
        runner.withPropertyValues("spring.profiles.active=" + profile).run(context -> {
            assertThat(context.getBean(ToxicFilterProperties.class).getBaseUrl()).isNullOrEmpty();
            assertThat(context.getBean(ToxicFilterClient.class).check("안녕하세요").reason()).isEqualTo("disabled");
        });
    }

    @Test
    void 주소와_키를_설정하면_그_서버에_키와_함께_요청한다() throws Exception {
        List<String> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestURI() + " " + exchange.getRequestHeaders().getFirst("X-API-Key"));
            byte[] body = "{\"prediction_level\":\"확실한 비속어\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            runner.withPropertyValues(
                    "TOXIC_FILTER_BASE_URL=http://localhost:" + server.getAddress().getPort(),
                    "TOXIC_FILTER_API_KEY=test-key").run(context ->
                    assertThat(context.getBean(ToxicFilterClient.class).check("검사할 글").blocked()).isTrue());
        } finally {
            server.stop(0);
        }

        assertThat(requests).containsExactly("/predict test-key");
    }
}
