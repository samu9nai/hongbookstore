package com.hongik.books.config;

import com.hongik.books.auth.jwt.StompAuthInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.*;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker // ✅ 이게 있어야 함!
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthInterceptor stompAuthInterceptor;
    private final TaskScheduler messageBrokerTaskScheduler;

    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private List<String> allowedOrigins;

    // 스케줄러는 이 설정을 읽는 브로커 설정이 만들어서 @Lazy가 없으면 서로를 기다린다
    public WebSocketConfig(StompAuthInterceptor stompAuthInterceptor,
                           @Lazy TaskScheduler messageBrokerTaskScheduler) {
        this.stompAuthInterceptor = stompAuthInterceptor;
        this.messageBrokerTaskScheduler = messageBrokerTaskScheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-stomp")
                .setAllowedOrigins(allowedOrigins.toArray(String[]::new))
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/sub", "/queue") // 일반 구독 + 유저 큐 지원
                // 주고받는 신호가 없으면 네트워크가 끊겨도 양쪽이 알지 못한다. 값은 @stomp/stompjs의 기본값에 맞춘다
                .setHeartbeatValue(new long[]{10_000, 10_000})
                .setTaskScheduler(messageBrokerTaskScheduler);
        registry.setApplicationDestinationPrefixes("/pub"); // 클라이언트가 보낼 때 prefix
        registry.setUserDestinationPrefix("/user"); // convertAndSendToUser 대상 접두사
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthInterceptor);
    }
}
