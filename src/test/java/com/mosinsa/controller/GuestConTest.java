package com.mosinsa.controller;

import com.mosinsa.guest.GuestPolicy;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 비로그인 시작 / 상태 / 연장 / 종료 */
@WebMvcTest(GuestCon.class)
class GuestConTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void startCreatesNewGuestSessionAndGoesToPortal() throws Exception {
        MockHttpSession old = new MockHttpSession();
        MvcResult result = mockMvc.perform(post("/guest/start.do").session(old))
                .andExpect(redirectedUrl("/portal/portal.do"))
                .andReturn();

        HttpSession now = result.getRequest().getSession(false);
        assertThat(old.isInvalid()).isTrue();                  // 예전 세션은 버림
        assertThat(GuestPolicy.isGuest(now)).isTrue();
    }

    @Test
    void memberStaysMemberWhenPressingGuest() throws Exception {
        MockHttpSession member = new MockHttpSession();
        member.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");
        mockMvc.perform(post("/guest/start.do").session(member)).andExpect(redirectedUrl("/portal/portal.do"));
        assertThat(member.isInvalid()).isFalse();
        assertThat(GuestPolicy.isGuest(member)).isFalse();
    }

    @Test
    void statusOfActiveGuest() throws Exception {
        mockMvc.perform(get("/guest/status.do").session(TestSessions.guestStartedAgo(Duration.ofMinutes(4), Duration.ofMinutes(4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("ACTIVE"))
                .andExpect(jsonPath("$.promptIn").value(360))
                .andExpect(jsonPath("$.endsIn").value(1560));
    }

    @Test
    void yesDuringQuestionExtends() throws Exception {
        MockHttpSession asking = TestSessions.guestStartedAgo(Duration.ofSeconds(620), Duration.ofSeconds(620));
        mockMvc.perform(post("/guest/extend.do").session(asking))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("ACTIVE"))
                .andExpect(jsonPath("$.promptIn").value(600));  // 다시 10분 뒤 확인
    }

    @Test
    void yesTooLateGoesToLogin() throws Exception {
        MockHttpSession noAnswer = TestSessions.guestStartedAgo(Duration.ofMinutes(12), Duration.ofMinutes(12));
        mockMvc.perform(post("/guest/extend.do").session(noAnswer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.redirect").value("/login.do?guest=timeout"));
        assertThat(noAnswer.isInvalid()).isTrue();
    }

    @Test
    void notGuestGets401() throws Exception {
        mockMvc.perform(get("/guest/status.do"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.redirect").value("/login.do"));
    }

    @Test
    void noEndsGuestSession() throws Exception {
        MockHttpSession guest = TestSessions.guest();
        mockMvc.perform(post("/guest/end.do").session(guest).param("reason", "ended"))
                .andExpect(redirectedUrl("/login.do?guest=ended"));
        assertThat(guest.isInvalid()).isTrue();
    }

    @Test
    void endDoesNotLogOutMembers() throws Exception {
        MockHttpSession member = new MockHttpSession();
        member.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");
        mockMvc.perform(post("/guest/end.do").session(member).param("reason", "<script>"))
                .andExpect(redirectedUrl("/login.do?guest=ended"));   // 이상한 이유 값은 ended 로
        assertThat(member.isInvalid()).isFalse();
    }
}
