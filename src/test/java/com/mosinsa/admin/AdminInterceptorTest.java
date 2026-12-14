package com.mosinsa.admin;

import com.mosinsa.controller.LoginCon;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@ExtendWith(OutputCaptureExtension.class)   // 로그 출력을 잡아서 확인
class AdminInterceptorTest {

    UserRepository userRepository = mock(UserRepository.class);
    AdminInterceptor interceptor;

    MockHttpServletRequest request;
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockHttpSession session = new MockHttpSession();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        given(provider.getObject()).willReturn(userRepository);
        interceptor = new AdminInterceptor(provider);

        request = new MockHttpServletRequest("POST", "/admin/product/stock.do");
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("User-Agent", "evil-script/1.0");
    }

    /** 세션에는 loginRole 로 로그인했다고 저장, DB 에는 지금 상태가 dbUser */
    private void loggedIn(String loginRole, User dbUser) {
        session.setAttribute(LoginCon.SESSION_USER_ID, 10L);
        session.setAttribute(LoginCon.SESSION_LOGIN_ID, "user10");
        session.setAttribute(LoginCon.SESSION_ROLE, loginRole);
        request.setSession(session);
        given(userRepository.findById(10L)).willReturn(Optional.ofNullable(dbUser));
    }

    private static User user(User.Role role, User.Status status) {
        return new User("user10", "hash", "테스트", "u10@test.com", role, status);
    }

    @Test
    void activeAdminPasses() throws Exception {
        loggedIn("ADMIN", user(User.Role.ADMIN, User.Status.ACTIVE));

        assertThat(interceptor.preHandle(request, response, null)).isTrue();
    }

    @Test
    void notLoggedInRedirectsToLogin(CapturedOutput output) throws Exception {
        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(response.getRedirectedUrl()).isEqualTo("/login.do");
        assertThat(output).contains("[관리자 접근 차단] 로그인 안 함", "ip=203.0.113.7");
    }

    @Test
    void normalUserIsForbiddenAndLogged(CapturedOutput output) throws Exception {
        loggedIn("USER", user(User.Role.USER, User.Status.ACTIVE));

        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(output).contains("[관리자 접근 차단] 권한 없음", "loginId=user10", "userId=10",
                "ip=203.0.113.7", "POST /admin/product/stock.do", "ua=evil-script/1.0");
    }

    /** 세션에는 ADMIN 으로 남아 있어도 DB 에서 권한을 뺏었으면 바로 차단 */
    @Test
    void demotedAdminIsBlockedImmediately() throws Exception {
        loggedIn("ADMIN", user(User.Role.USER, User.Status.ACTIVE));

        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(session.getAttribute(LoginCon.SESSION_ROLE)).isEqualTo("USER");   // 헤더 버튼도 사라지게 세션 갱신
    }

    /** 로그인한 뒤 계정이 잠기면 세션을 끊고 로그인 화면으로 */
    @Test
    void lockedAdminSessionIsInvalidated(CapturedOutput output) throws Exception {
        loggedIn("ADMIN", user(User.Role.ADMIN, User.Status.LOCKED));

        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(response.getRedirectedUrl()).isEqualTo("/login.do");
        assertThat(session.isInvalid()).isTrue();
        assertThat(output).contains("사용할 수 없는 계정 → 세션 종료", "status=LOCKED");
    }

    @Test
    void withdrawnAdminSessionIsInvalidated() throws Exception {
        loggedIn("ADMIN", user(User.Role.ADMIN, User.Status.WITHDRAWN));

        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(session.isInvalid()).isTrue();
    }

    /** DB 에서 회원이 지워졌으면 세션을 끊음 */
    @Test
    void deletedUserSessionIsInvalidated(CapturedOutput output) throws Exception {
        loggedIn("ADMIN", null);

        assertThat(interceptor.preHandle(request, response, null)).isFalse();
        assertThat(session.isInvalid()).isTrue();
        assertThat(output).contains("status=DELETED");
    }

    /** 일반 회원이었다가 관리자가 된 경우: 다시 로그인하지 않아도 통과 */
    @Test
    void promotedUserPasses() throws Exception {
        loggedIn("USER", user(User.Role.ADMIN, User.Status.ACTIVE));

        assertThat(interceptor.preHandle(request, response, null)).isTrue();
        assertThat(session.getAttribute(LoginCon.SESSION_ROLE)).isEqualTo("ADMIN");
    }

    /** 주소에 줄바꿈을 넣어 가짜 로그 줄을 만들지 못하게 */
    @Test
    void logInjectionIsBlocked() {
        assertThat(AdminInterceptor.clean("/admin\r\n2026-01-01 INFO 가짜 로그")).doesNotContain("\n", "\r");
        assertThat(AdminInterceptor.clean(null)).isEqualTo("-");
        assertThat(AdminInterceptor.clean("a".repeat(500))).hasSize(303);
    }
}
