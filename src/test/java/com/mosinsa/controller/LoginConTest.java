package com.mosinsa.controller;

import com.mosinsa.user.LoginFailReason;
import com.mosinsa.user.LoginResult;
import com.mosinsa.user.LoginService;
import com.mosinsa.user.User;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(LoginCon.class)
class LoginConTest {

    @Autowired
    MockMvc mockMvc;

    // 컨트롤러만 띄우는 테스트라 진짜 LoginService(DB 필요) 대신 가짜를 넣음
    @MockitoBean
    LoginService loginService;

    @Test
    void loginSuccessStoresUserInSession() throws Exception {
        User user = new User("user01", "hash", "김민준", "user01@test.com", User.Role.USER, User.Status.ACTIVE);
        given(loginService.login(eq("user01"), eq("test1234"), any(), any()))
                .willReturn(LoginResult.success(user));

        MvcResult result = mockMvc.perform(post("/login.do").param("username", "user01").param("password", "test1234"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.redirect").value("/portal/portal.do"))
                .andReturn();

        HttpSession session = result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(session.getAttribute(LoginCon.SESSION_LOGIN_ID)).isEqualTo("user01");
        assertThat(session.getAttribute(LoginCon.SESSION_USER_NAME)).isEqualTo("김민준");
        assertThat(session.getAttribute(LoginCon.SESSION_ROLE)).isEqualTo("USER");
    }

    @Test
    void loginFailureReturnsMessage() throws Exception {
        given(loginService.login(eq("user01"), eq("wrong"), any(), any()))
                .willReturn(LoginResult.failure(LoginFailReason.BAD_PASSWORD));

        mockMvc.perform(post("/login.do").param("username", "user01").param("password", "wrong"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(LoginFailReason.BAD_PASSWORD.getMessage()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/login", "/login.do"})
    void loginPageRenders(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));
    }

    @Test
    void loggedInUserIsRedirectedFromLoginPage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");

        mockMvc.perform(get("/login.do").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portal/portal.do"));
    }

    @Test
    void blankInputFails() throws Exception {
        mockMvc.perform(post("/login.do").param("username", "").param("password", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void loginCheckInfo() throws Exception {
        mockMvc.perform(get("/logincheck.do"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portal/portal.do"));



    }

    @Test
    void loginPageHasGuestButtonInsteadOfPortalLinks() throws Exception {
        mockMvc.perform(get("/login.do"))
                .andExpect(content().string(allOf(
                        containsString("action=\"/guest/start.do\""),
                        containsString("비로그인으로 쇼핑하기"),
                        not(containsString("포탈 둘러보기")),
                        not(containsString("포탈 먼저 둘러보기")))));
    }

    @Test
    void loginPageExplainsWhyGuestEnded() throws Exception {
        mockMvc.perform(get("/login.do").param("guest", "expired"))
                .andExpect(content().string(containsString("비로그인 이용 시간(최대 30분)이 끝났어요")));
        mockMvc.perform(get("/login.do").param("guest", "<b>x</b>"))
                .andExpect(content().string(not(containsString("class=\"guest-notice\""))));
    }

    @Test
    void loginFromGuestRemovesGuestTimer() throws Exception {
        User user = new User("user01", "hash", "김민준", "user01@test.com", User.Role.USER, User.Status.ACTIVE);
        given(loginService.login(eq("user01"), eq("test1234"), any(), any())).willReturn(LoginResult.success(user));

        MockHttpSession guest = TestSessions.guest();
        MvcResult result = mockMvc.perform(post("/login.do").session(guest)
                        .param("username", "user01").param("password", "test1234"))
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        HttpSession session = result.getRequest().getSession(false);
        assertThat(com.mosinsa.guest.GuestPolicy.isGuest(session)).isFalse();
        assertThat(session.getAttribute(LoginCon.SESSION_LOGIN_ID)).isEqualTo("user01");
    }

    @Test
    void logoutRedirectsToPortal() throws Exception {
        mockMvc.perform(get("/logout.do"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portal/portal.do"));
    }
}
