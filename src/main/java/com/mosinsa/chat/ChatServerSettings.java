package com.mosinsa.chat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 상담을 어느 서버로 할지 (application.yml 의 mosinsa.chat.*, 값은 chat-server/.env)
 *   java   : 이 쇼핑몰 안의 웹소켓 /ws/chat (ChatWebSocketHandler)
 *   python : chat-server 폴더의 파이썬 FastAPI 서버 (이 쇼핑몰은 채팅 토큰만 발급)
 */
@Component
public class ChatServerSettings {

    public static final String TOKEN_URL = "/chat/token.do";

    private final String server;
    private final String serverUrl;
    private final String jwtSecret;

    public ChatServerSettings(@Value("${mosinsa.chat.server:java}") String server,
                              @Value("${mosinsa.chat.server-url:ws://localhost:9000/ws/chat}") String serverUrl,
                              @Value("${mosinsa.chat.jwt-secret:}") String jwtSecret) {
        this.server = server.trim().toLowerCase();
        this.serverUrl = serverUrl.trim();
        this.jwtSecret = jwtSecret;
    }

    public boolean isPython() {
        return "python".equals(server);
    }

    /** 브라우저가 접속할 웹소켓 주소 (java 면 null → 브라우저가 같은 사이트의 /ws/chat 사용) */
    public String socketUrl() {
        return isPython() ? serverUrl : null;
    }

    /** 브라우저가 먼저 토큰을 받아 올 주소 (java 면 토큰이 필요 없어서 null) */
    public String tokenUrl() {
        return isPython() ? TOKEN_URL : null;
    }

    /** HS256 서명 키는 32바이트(256비트) 이상이어야 안전 */
    public boolean hasValidSecret() {
        return jwtSecret != null && jwtSecret.getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    String jwtSecret() {
        return jwtSecret;
    }
}
