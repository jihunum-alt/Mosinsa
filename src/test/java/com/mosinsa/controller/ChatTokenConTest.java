package com.mosinsa.controller;

import com.mosinsa.chat.ChatServerSettings;
import com.mosinsa.chat.ChatTokenIssuer;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatTokenCon.class)
@Import({ChatServerSettings.class, ChatTokenIssuer.class})
@TestPropertySource(properties = {   // chat-server/.env 와 상관없이 테스트용 값으로 고정
        "mosinsa.chat.server=python",
        "mosinsa.chat.jwt-secret=test-secret-test-secret-test-secret-1234"
})
class ChatTokenConTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        given(userRepository.findById(1L)).willReturn(Optional.of(
                new User("user01", "h", "김민준", "u1@test.com", User.Role.USER, User.Status.ACTIVE)));
        given(userRepository.findById(3L)).willReturn(Optional.of(
                new User("user03", "h", "박도윤", "u3@test.com", User.Role.USER, User.Status.LOCKED)));
    }

    private static MockHttpSession loggedIn(long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(LoginCon.SESSION_USER_ID, userId);
        return session;
    }

    @Test
    void loggedInUserGetsToken() throws Exception {
        mockMvc.perform(get("/chat/token.do").session(loggedIn(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(60))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void notLoggedInGets401() throws Exception {
        mockMvc.perform(get("/chat/token.do"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void lockedUserGets403() throws Exception {
        mockMvc.perform(get("/chat/token.do").session(loggedIn(3L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", not(containsString("token"))));
    }

    @Test
    void deletedUserGets403() throws Exception {
        given(userRepository.findById(99L)).willReturn(Optional.empty());
        mockMvc.perform(get("/chat/token.do").session(loggedIn(99L)))
                .andExpect(status().isForbidden());
    }
}
