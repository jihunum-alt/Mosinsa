package com.mosinsa.chat;

import com.mosinsa.controller.LoginCon;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class ChatHandshakeInterceptorTest {

    UserRepository userRepository = mock(UserRepository.class);
    ChatHandshakeInterceptor interceptor;
    MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/ws/chat");
    MockHttpServletResponse servletResponse = new MockHttpServletResponse();
    Map<String, Object> attributes = new HashMap<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        given(provider.getObject()).willReturn(userRepository);
        interceptor = new ChatHandshakeInterceptor(provider);
    }

    private boolean handshake() throws Exception {
        ServletServerHttpResponse response = new ServletServerHttpResponse(servletResponse);
        boolean ok = interceptor.beforeHandshake(new ServletServerHttpRequest(servletRequest), response, null, attributes);
        response.flush();
        return ok;
    }

    private void loggedIn(long userId, User dbUser) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(LoginCon.SESSION_USER_ID, userId);
        session.setAttribute(LoginCon.SESSION_ROLE, "ADMIN");   // 세션 값은 믿지 않음 (DB 로 판단)
        servletRequest.setSession(session);
        given(userRepository.findById(userId)).willReturn(Optional.ofNullable(dbUser));
    }

    @Test
    void notLoggedInIsRejected() throws Exception {
        assertThat(handshake()).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void lockedUserIsRejected() throws Exception {
        loggedIn(3L, new User("user03", "h", "박도윤", "u3@test.com", User.Role.USER, User.Status.LOCKED));
        assertThat(handshake()).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void roleComesFromDatabaseNotSession() throws Exception {
        // 세션에는 ADMIN 이라고 적혀 있어도 DB 가 USER 면 고객으로 연결
        loggedIn(1L, new User("user01", "h", "김민준", "u1@test.com", User.Role.USER, User.Status.ACTIVE));

        assertThat(handshake()).isTrue();
        ChatUser user = (ChatUser) attributes.get(ChatUser.ATTRIBUTE);
        assertThat(user.loginId()).isEqualTo("user01");
        assertThat(user.admin()).isFalse();
    }

    @Test
    void activeAdminConnectsAsAdmin() throws Exception {
        loggedIn(7L, new User("admin", "h", "관리자", "a@test.com", User.Role.ADMIN, User.Status.ACTIVE));

        assertThat(handshake()).isTrue();
        assertThat(((ChatUser) attributes.get(ChatUser.ATTRIBUTE)).admin()).isTrue();
    }
}
