package com.mosinsa.chat;

import com.mosinsa.controller.LoginCon;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.Optional;

/**
 * 웹소켓 연결(핸드셰이크) 직전에 실행: 로그인한 정상 회원만 연결 허용
 *   - 로그인 세션의 회원 번호로 DB 를 다시 조회해서 상태(ACTIVE)와 권한(ADMIN 여부)을 확인
 *   - 확인된 정보로 ChatUser 를 만들어 웹소켓 세션에 넣어 둠 → 이후 메시지는 이 값으로만 판단
 */
@Component
public class ChatHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    /** @WebMvcTest 에는 DB 빈이 없어서 필요할 때 꺼내 쓰도록 ObjectProvider 로 받음 (AdminInterceptor 와 같은 이유) */
    private final ObjectProvider<UserRepository> userRepository;

    public ChatHandshakeInterceptor(ObjectProvider<UserRepository> userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
        HttpSession session = servletRequest.getServletRequest().getSession(false);
        Object sessionUserId = session == null ? null : session.getAttribute(LoginCon.SESSION_USER_ID);
        if (!(sessionUserId instanceof Long userId)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        Optional<User> found = userRepository.getObject().findById(userId);
        if (found.isEmpty() || !found.get().isActive()) {
            securityLog.warn("[상담 연결 차단] 사용할 수 없는 계정 | userId={} | ip={}",
                    userId, servletRequest.getServletRequest().getRemoteAddr());
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }

        User user = found.get();
        // userId 는 방금 DB 에서 찾은 회원 번호와 같은 값
        attributes.put(ChatUser.ATTRIBUTE, new ChatUser(userId, user.getLoginId(), user.getName(),
                user.getRole() == User.Role.ADMIN));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
