package com.mosinsa.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 로그인 이력 (LOGIN_HISTORY 테이블)
 *   없는 아이디로 시도한 경우도 남기므로 userId 는 null 일 수 있음
 */
@Entity
@Table(name = "LOGIN_HISTORY")
public class LoginHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "HISTORY_ID")
    private Long id;

    @Column(name = "USER_ID")
    private Long userId;

    @Column(name = "LOGIN_ID", nullable = false, length = 50)
    private String loginId;

    @Column(name = "SUCCESS_YN", nullable = false, length = 1)
    private String successYn;

    @Column(name = "FAIL_REASON", length = 100)
    private String failReason;

    @Column(name = "IP_ADDRESS", length = 45)
    private String ipAddress;

    @Column(name = "USER_AGENT", length = 500)
    private String userAgent;

    @Column(name = "LOGIN_AT", nullable = false)
    private LocalDateTime loginAt;

    protected LoginHistory() {
    }

    private LoginHistory(Long userId, String loginId, boolean success, LoginFailReason failReason,
                         String ipAddress, String userAgent) {
        this.userId = userId;
        this.loginId = cut(loginId, 50);
        this.successYn = success ? "Y" : "N";
        this.failReason = failReason == null ? null : failReason.name();
        this.ipAddress = cut(ipAddress, 45);
        this.userAgent = cut(userAgent, 500);
        this.loginAt = LocalDateTime.now();
    }

    public static LoginHistory success(Long userId, String loginId, String ipAddress, String userAgent) {
        return new LoginHistory(userId, loginId, true, null, ipAddress, userAgent);
    }

    public static LoginHistory failure(Long userId, String loginId, LoginFailReason reason,
                                       String ipAddress, String userAgent) {
        return new LoginHistory(userId, loginId, false, reason, ipAddress, userAgent);
    }

    /** 컬럼 길이를 넘는 값은 잘라서 저장 (INSERT 오류 방지) */
    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getLoginId() { return loginId; }
    public String getSuccessYn() { return successYn; }
    public String getFailReason() { return failReason; }
    public String getIpAddress() { return ipAddress; }
    public String getUserAgent() { return userAgent; }
    public LocalDateTime getLoginAt() { return loginAt; }
}
