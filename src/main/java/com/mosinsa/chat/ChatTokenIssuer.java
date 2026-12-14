package com.mosinsa.chat;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * 파이썬 채팅 서버에 보여 줄 "채팅 토큰"(JWT) 만들기
 *
 *   JWT = 내용(누구인지) + 서명. 서명은 비밀 키로 만들어서, 키를 모르면 내용을 바꿀 수 없음
 *   파이썬 서버(chat-server/auth.py)는 같은 비밀 키로 서명을 검사함
 *
 *   - 유효 시간 60초: 연결할 때 한 번만 쓰고 버림 (다시 연결할 때는 새로 받음)
 *   - jti(고유 번호): 파이썬 서버가 같은 토큰을 두 번 못 쓰게 막을 때 사용
 *   - iss/aud: "쇼핑몰이 채팅 서버용으로 발급한 토큰"이라는 표시
 */
@Component
public class ChatTokenIssuer {

    public static final String ISSUER = "mosinsa-shop";
    public static final String AUDIENCE = "mosinsa-chat";
    public static final long TTL_SECONDS = 60;

    private final ChatServerSettings settings;
    private final Clock clock;

    /** 스프링이 쓰는 생성자 (생성자가 두 개라서 어느 것을 쓸지 @Autowired 로 알려 줌) */
    @Autowired
    public ChatTokenIssuer(ChatServerSettings settings) {
        this(settings, Clock.systemUTC());
    }

    /** 테스트에서 시각을 고정할 때 사용 */
    ChatTokenIssuer(ChatServerSettings settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    public String issue(long userId, String loginId, String name, boolean admin) {
        if (!settings.hasValidSecret()) {
            throw new IllegalStateException("CHAT_JWT_SECRET 가 없거나 32바이트보다 짧습니다.");
        }
        SecretKey key = Keys.hmacShaKeyFor(settings.jwtSecret().getBytes(StandardCharsets.UTF_8));
        Instant now = clock.instant();

        return Jwts.builder()
                .issuer(ISSUER)
                .audience().add(AUDIENCE).and()
                .subject(String.valueOf(userId))
                .id(UUID.randomUUID().toString())
                .claim("loginId", loginId)
                .claim("name", name)
                .claim("admin", admin)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(TTL_SECONDS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
