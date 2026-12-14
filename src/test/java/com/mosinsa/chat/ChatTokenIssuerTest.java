package com.mosinsa.chat;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 자바가 만든 토큰이 파이썬 서버(chat-server/auth.py)가 기대하는 모양인지 */
class ChatTokenIssuerTest {

    static final String SECRET = "test-secret-test-secret-test-secret-1234";
    static final ChatServerSettings SETTINGS = new ChatServerSettings("python", "ws://localhost:9000/ws/chat", SECRET);

    private static Claims parse(String token, String secret) {
        return Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @Test
    void tokenHasEverythingPythonServerChecks() {
        String token = new ChatTokenIssuer(SETTINGS).issue(7L, "admin", "관리자", true);
        Claims c = parse(token, SECRET);

        assertThat(c.getIssuer()).isEqualTo("mosinsa-shop");            // auth.py ISSUER
        assertThat(c.getAudience()).containsExactly("mosinsa-chat");    // auth.py AUDIENCE
        assertThat(c.getSubject()).isEqualTo("7");                      // sub = 회원 번호
        assertThat(c.getId()).isNotBlank();                             // jti (재사용 방지)
        assertThat(c.get("loginId", String.class)).isEqualTo("admin");
        assertThat(c.get("name", String.class)).isEqualTo("관리자");
        assertThat(c.get("admin", Boolean.class)).isTrue();
        assertThat(c.getExpiration().getTime() - c.getIssuedAt().getTime()).isEqualTo(60_000);   // 60초
    }

    @Test
    void everyTokenHasDifferentId() {
        ChatTokenIssuer issuer = new ChatTokenIssuer(SETTINGS);
        String id1 = parse(issuer.issue(1L, "user01", "김민준", false), SECRET).getId();
        String id2 = parse(issuer.issue(1L, "user01", "김민준", false), SECRET).getId();
        assertThat(id1).isNotEqualTo(id2);
    }

    @Test
    void otherKeyCannotVerify() {
        String token = new ChatTokenIssuer(SETTINGS).issue(1L, "user01", "김민준", false);
        assertThatThrownBy(() -> parse(token, "other-secret-other-secret-other-secret!"))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void expiresAfter60Seconds() {
        Clock twoMinutesAgo = Clock.fixed(Instant.now().minusSeconds(120), ZoneOffset.UTC);
        String old = new ChatTokenIssuer(SETTINGS, twoMinutesAgo).issue(1L, "user01", "김민준", false);
        assertThatThrownBy(() -> parse(old, SECRET)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void refusesShortSecret() {
        ChatServerSettings weak = new ChatServerSettings("python", "ws://x", "short");
        assertThat(weak.hasValidSecret()).isFalse();
        assertThatThrownBy(() -> new ChatTokenIssuer(weak).issue(1L, "user01", "김민준", false))
                .isInstanceOf(IllegalStateException.class);
    }
}
