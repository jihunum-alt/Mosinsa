package com.mosinsa.chat;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/**
 * 웹소켓 주소 등록: /ws/chat
 *   setAllowedOrigins 를 따로 지정하지 않으면 "같은 사이트에서 연 페이지"만 연결 가능 (스프링 기본값)
 *   → 다른 사이트가 로그인 쿠키를 이용해 몰래 연결하는 공격(CSWSH)을 막음. "*" 로 바꾸지 말 것
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatHandler;
    private final ChatHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(ChatWebSocketHandler chatHandler, ChatHandshakeInterceptor handshakeInterceptor) {
        this.chatHandler = chatHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatHandler, "/ws/chat")
                .addInterceptors(handshakeInterceptor);
    }

    /** 메시지 한 개의 최대 크기 (8KB) - 너무 큰 메시지로 서버 메모리를 쓰게 하는 공격 방지 */
    @Bean
    public ServletServerContainerFactoryBean webSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(8 * 1024);
        container.setMaxBinaryMessageBufferSize(8 * 1024);
        container.setMaxSessionIdleTimeout(30L * 60 * 1000);   // 30분 동안 아무것도 안 오면 끊음
        return container;
    }
}
