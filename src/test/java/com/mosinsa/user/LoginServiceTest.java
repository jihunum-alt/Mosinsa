package com.mosinsa.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * LoginService 단위 테스트 (DB 없이 Repository 를 가짜로 대체)
 */
class LoginServiceTest {

    private static final String HASH = new BCryptPasswordEncoder().encode("test1234");

    UserRepository userRepository;
    LoginHistoryRepository historyRepository;
    LoginService loginService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        historyRepository = mock(LoginHistoryRepository.class);
        loginService = new LoginService(userRepository, historyRepository);
    }

    private User user(User.Status status) {
        return new User("user01", HASH, "김민준", "user01@test.com", User.Role.USER, status);
    }

    @Test
    void successResetsFailCountAndRecordsHistory() {
        User user = user(User.Status.ACTIVE);
        user.loginFailed();
        given(userRepository.findByLoginId("user01")).willReturn(Optional.of(user));

        LoginResult result = loginService.login("user01", "test1234", "127.0.0.1", "JUnit");

        assertThat(result.isSuccess()).isTrue();
        assertThat(user.getFailCount()).isZero();
        assertThat(user.getLastLoginAt()).isNotNull();
        verify(historyRepository).save(argThat(h -> "Y".equals(h.getSuccessYn())));
    }

    @Test
    void unknownIdFails() {
        given(userRepository.findByLoginId("nobody")).willReturn(Optional.empty());

        LoginResult result = loginService.login("nobody", "test1234", "127.0.0.1", "JUnit");

        assertThat(result.failReason()).isEqualTo(LoginFailReason.NO_USER);
        verify(historyRepository).save(argThat(h -> "N".equals(h.getSuccessYn()) && h.getUserId() == null
                && "NO_USER".equals(h.getFailReason())));
    }

    @Test
    void wrongPasswordIncreasesFailCount() {
        User user = user(User.Status.ACTIVE);
        given(userRepository.findByLoginId("user01")).willReturn(Optional.of(user));

        LoginResult result = loginService.login("user01", "wrong", "127.0.0.1", "JUnit");

        assertThat(result.failReason()).isEqualTo(LoginFailReason.BAD_PASSWORD);
        assertThat(user.getFailCount()).isEqualTo(1);
        assertThat(user.getStatus()).isEqualTo(User.Status.ACTIVE);
    }

    @Test
    void fifthWrongPasswordLocksAccount() {
        User user = user(User.Status.ACTIVE);
        given(userRepository.findByLoginId("user01")).willReturn(Optional.of(user));

        LoginResult result = null;
        for (int i = 0; i < User.MAX_FAIL_COUNT; i++) {
            result = loginService.login("user01", "wrong", "127.0.0.1", "JUnit");
        }

        assertThat(result.failReason()).isEqualTo(LoginFailReason.LOCKED);
        assertThat(user.getStatus()).isEqualTo(User.Status.LOCKED);
    }

    @Test
    void lockedAccountFailsEvenWithCorrectPassword() {
        given(userRepository.findByLoginId("user01")).willReturn(Optional.of(user(User.Status.LOCKED)));

        LoginResult result = loginService.login("user01", "test1234", "127.0.0.1", "JUnit");

        assertThat(result.failReason()).isEqualTo(LoginFailReason.LOCKED);
    }

    @Test
    void withdrawnAccountFails() {
        given(userRepository.findByLoginId("user01")).willReturn(Optional.of(user(User.Status.WITHDRAWN)));

        LoginResult result = loginService.login("user01", "test1234", "127.0.0.1", "JUnit");

        assertThat(result.failReason()).isEqualTo(LoginFailReason.WITHDRAWN);
    }

    @Test
    void longUserAgentIsCutToColumnSize() {
        given(userRepository.findByLoginId(any())).willReturn(Optional.empty());

        loginService.login("nobody", "x", "127.0.0.1", "A".repeat(800));

        verify(historyRepository).save(argThat(h -> h.getUserAgent().length() == 500));
    }
}
