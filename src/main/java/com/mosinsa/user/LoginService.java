package com.mosinsa.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 로그인 처리
 *   1. LOGIN_ID 로 회원 조회 (없으면 실패)
 *   2. STATUS 확인 (LOCKED / WITHDRAWN 이면 실패)
 *   3. BCrypt 로 비밀번호 비교
 *   4. 실패 시 FAIL_COUNT + 1 (5회면 LOCKED), 성공 시 FAIL_COUNT = 0, LAST_LOGIN_AT 갱신
 *   5. LOGIN_HISTORY 에 성공/실패 기록
 */
@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    private final UserRepository userRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public LoginService(UserRepository userRepository, LoginHistoryRepository loginHistoryRepository) {
        this.userRepository = userRepository;
        this.loginHistoryRepository = loginHistoryRepository;
    }

    @Transactional
    public LoginResult login(String loginId, String rawPassword, String ipAddress, String userAgent) {
        Optional<User> found = userRepository.findByLoginId(loginId);

        // 1. 없는 아이디
        if (found.isEmpty()) {
            return fail(null, loginId, LoginFailReason.NO_USER, ipAddress, userAgent);
        }
        User user = found.get();

        // 2. 잠금 / 탈퇴 계정
        if (user.getStatus() == User.Status.LOCKED) {
            return fail(user.getId(), loginId, LoginFailReason.LOCKED, ipAddress, userAgent);
        }
        if (user.getStatus() == User.Status.WITHDRAWN) {
            return fail(user.getId(), loginId, LoginFailReason.WITHDRAWN, ipAddress, userAgent);
        }

        // 3. 비밀번호 비교
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            user.loginFailed();   // FAIL_COUNT + 1 (트랜잭션 끝날 때 자동 UPDATE)
            // 이번 실패로 잠겼다면 잠금 안내를 보여줌
            LoginFailReason reason = user.isActive() ? LoginFailReason.BAD_PASSWORD : LoginFailReason.LOCKED;
            return fail(user.getId(), loginId, reason, ipAddress, userAgent);
        }

        // 4. 성공
        user.loginSucceeded();
        loginHistoryRepository.save(LoginHistory.success(user.getId(), loginId, ipAddress, userAgent));
        log.info("로그인 성공: {}", loginId);
        return LoginResult.success(user);
    }

    private LoginResult fail(Long userId, String loginId, LoginFailReason reason,
                             String ipAddress, String userAgent) {
        loginHistoryRepository.save(LoginHistory.failure(userId, loginId, reason, ipAddress, userAgent));
        log.info("로그인 실패: {} ({})", loginId, reason);
        return LoginResult.failure(reason);
    }
}
