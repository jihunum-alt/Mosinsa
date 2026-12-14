package com.mosinsa.controller;

import com.mosinsa.chat.ChatServerSettings;
import com.mosinsa.chat.ChatTokenIssuer;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

/**
 * 파이썬 채팅 서버용 토큰 발급
 *
 *   GET /chat/token.do  → {"token":"...", "expiresIn":60}
 *
 * 파이썬 서버는 이 쇼핑몰의 로그인 세션을 볼 수 없어서,
 * 쇼핑몰이 "이 사람은 로그인한 누구다"라는 서명된 토큰을 만들어 주고 파이썬이 그 서명을 검사함
 *   - 로그인한 정상(ACTIVE) 회원만 발급, 관리자 여부는 세션이 아니라 DB 로 판단
 *   - 다른 사이트는 이 응답을 읽을 수 없음 (CORS 허용을 안 했으므로 브라우저가 막음)
 *   - 캐시 금지 (토큰이 브라우저/프록시 캐시에 남지 않게)
 */
@RestController
public class ChatTokenCon {

    private static final Logger log = LoggerFactory.getLogger(ChatTokenCon.class);
    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    private final ChatServerSettings settings;
    private final ChatTokenIssuer issuer;
    private final UserRepository userRepository;

    public ChatTokenCon(ChatServerSettings settings, ChatTokenIssuer issuer, UserRepository userRepository) {
        this.settings = settings;
        this.issuer = issuer;
        this.userRepository = userRepository;
    }

    @GetMapping(ChatServerSettings.TOKEN_URL)
    public ResponseEntity<Map<String, Object>> token(HttpServletRequest request) {
        // 1. 파이썬 서버를 쓰는 설정일 때만
        if (!settings.isPython()) {
            return reply(HttpStatus.NOT_FOUND, "파이썬 채팅 서버를 쓰지 않는 설정입니다.");
        }
        // 2. 로그인했는지 (세션의 회원 번호)
        HttpSession session = request.getSession(false);
        Object sessionUserId = session == null ? null : session.getAttribute(LoginCon.SESSION_USER_ID);
        if (!(sessionUserId instanceof Long userId)) {
            return reply(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        // 3. 지금도 정상 회원인지 (DB)
        Optional<User> found = userRepository.findById(userId);
        if (found.isEmpty() || !found.get().isActive()) {
            securityLog.warn("[채팅 토큰 거부] 사용할 수 없는 계정 | userId={} | ip={}", userId, request.getRemoteAddr());
            return reply(HttpStatus.FORBIDDEN, "상담을 이용할 수 없는 계정입니다.");
        }
        // 4. 비밀 키 설정 확인
        if (!settings.hasValidSecret()) {
            log.error("CHAT_JWT_SECRET 가 없거나 짧습니다. chat-server/.env 를 확인하세요.");
            return reply(HttpStatus.SERVICE_UNAVAILABLE, "상담 서버 설정이 준비되지 않았습니다.");
        }
        // 5. 토큰 발급 (관리자 여부는 DB 값)
        User user = found.get();
        String token = issuer.issue(userId, user.getLoginId(), user.getName(), user.getRole() == User.Role.ADMIN);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("token", token, "expiresIn", ChatTokenIssuer.TTL_SECONDS));
    }

    private static ResponseEntity<Map<String, Object>> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("message", message));
    }
}
