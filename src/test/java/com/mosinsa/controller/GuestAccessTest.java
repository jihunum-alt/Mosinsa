package com.mosinsa.controller;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 쇼핑 화면 접근 검사 (SiteAccessInterceptor) */
@WebMvcTest(PortalCon.class)
@Import(GlobalModelAdvice.class)
class GuestAccessTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void anonymousGoesToLogin() throws Exception {
        mockMvc.perform(get("/portal/portal.do")).andExpect(redirectedUrl("/login.do"));
    }

    @Test
    void guestCanShop() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-prompt-in=\"600\"")));   // 10분 뒤 확인
    }

    @Test
    void guestCanStillSeePagesWhileBeingAsked() throws Exception {
        MockHttpSession asking = TestSessions.guestStartedAgo(Duration.ofSeconds(610), Duration.ofSeconds(610));
        mockMvc.perform(get("/portal/portal.do").session(asking))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-prompt-in=\"0\"")));     // 바로 확인 창
    }

    @Test
    void noAnswerEndsGuestSession() throws Exception {
        MockHttpSession noAnswer = TestSessions.guestStartedAgo(Duration.ofMinutes(12), Duration.ofMinutes(12));
        mockMvc.perform(get("/portal/portal.do").session(noAnswer))
                .andExpect(redirectedUrl("/login.do?guest=timeout"));
        assertThat(noAnswer.isInvalid()).isTrue();
    }

    @Test
    void thirtyMinutesEndsGuestSession() throws Exception {
        MockHttpSession expired = TestSessions.guestStartedAgo(Duration.ofMinutes(31), Duration.ofMinutes(1));
        mockMvc.perform(get("/portal/portal.do").session(expired))
                .andExpect(redirectedUrl("/login.do?guest=expired"));
        assertThat(expired.isInvalid()).isTrue();
    }

    @Test
    void memberHasNoTimeLimit() throws Exception {
        MockHttpSession member = new MockHttpSession();
        member.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");
        member.setAttribute(LoginCon.SESSION_USER_NAME, "김민준");
        mockMvc.perform(get("/portal/portal.do").session(member))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("guest-modal"))));
    }

    @Test
    void staticFilesAndLoginAreOpen() throws Exception {
        // 정적 파일은 막지 않음 (없는 파일이면 404, 로그인 화면으로 보내지 않음)
        mockMvc.perform(get("/story/assets/css/없는파일.css")).andExpect(status().isNotFound());
    }
}
