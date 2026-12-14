package com.mosinsa.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/** 공통 헤더가 로그인 상태에 따라 다르게 보이는지 (포탈 화면으로 확인) */
@WebMvcTest(PortalCon.class)
@Import(GlobalModelAdvice.class)
class HeaderLoginStateTest {

    @Autowired
    MockMvc mockMvc;

    private static MockHttpSession session(String name, String role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(LoginCon.SESSION_LOGIN_ID, "someone");
        session.setAttribute(LoginCon.SESSION_USER_NAME, name);
        session.setAttribute(LoginCon.SESSION_ROLE, role);
        return session;
    }

    /** 로그인 안 하면 쇼핑 화면 대신 로그인 화면으로 */
    @Test
    void anonymousIsSentToLogin() throws Exception {
        mockMvc.perform(get("/portal/portal.do"))
                .andExpect(redirectedUrl("/login.do"));
    }

    /** 비로그인 이용 중: 로그인 링크 + 남은 시간, 로그아웃·관리자 버튼은 없음 */
    @Test
    void guestSeesLoginLinkAndRemainingTime() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(TestSessions.guest()))
                .andExpect(content().string(allOf(
                        containsString(">로그인</a>"),
                        containsString("class=\"header-guest\""),
                        containsString("id=\"guest-modal\""),
                        containsString("guest.js"),
                        not(containsString("로그아웃")),
                        not(containsString("관리자 페이지")))));
    }

    @Test
    void normalUserSeesNameAndLogoutButNoAdminButton() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(session("김민준", "USER")))
                .andExpect(content().string(allOf(
                        containsString("<b>김민준</b>님"),
                        containsString("href=\"/logout.do\""),
                        not(containsString(">로그인</a>")),
                        not(containsString("관리자 페이지")))));
    }

    @Test
    void chatButtonIsOnEveryHeaderPage() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(TestSessions.guest()))
                .andExpect(content().string(allOf(
                        containsString("id=\"chat-fab\""),
                        containsString("매일 09:00 ~ 18:00"),
                        containsString("로그인하고 상담하기"),   // 로그인 안 하면 로그인 안내
                        containsString("chat.js"))));
    }

    @Test
    void loggedInCustomerGetsChatInput() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(session("김민준", "USER")))
                .andExpect(content().string(allOf(
                        containsString("id=\"chat-input\""),
                        not(containsString("로그인하고 상담하기")))));
    }

    @Test
    void adminIsSentToConsoleInsteadOfChatting() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(session("관리자", "ADMIN")))
                .andExpect(content().string(allOf(
                        containsString("상담원 화면 열기"),
                        not(containsString("id=\"chat-input\"")))));
    }

    @Test
    void adminSeesAdminButton() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(session("관리자", "ADMIN")))
                .andExpect(content().string(allOf(
                        containsString("class=\"header-admin-button\">관리자 페이지</a>"),
                        containsString("href=\"/admin/product.do\""))));
    }
}
