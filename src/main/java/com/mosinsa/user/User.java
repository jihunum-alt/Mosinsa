package com.mosinsa.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 회원 (USERS 테이블)
 */
@Entity
@Table(name = "USERS")
public class User {

    /** 연속 로그인 실패가 이 횟수에 도달하면 계정 잠금 */
    public static final int MAX_FAIL_COUNT = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "USER_ID")
    private Long id;

    @Column(name = "LOGIN_ID", nullable = false, unique = true, length = 50)
    private String loginId;

    @Column(name = "PASSWORD_HASH", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "NAME", nullable = false, length = 50)
    private String name;

    @Column(name = "EMAIL", nullable = false, length = 100)
    private String email;

    @Column(name = "PHONE", length = 20)
    private String phone;

    @Column(name = "BIRTH_DATE")
    private LocalDate birthDate;

    @Column(name = "GENDER", length = 1)
    private String gender;

    @Enumerated(EnumType.STRING)
    @Column(name = "ROLE", nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "FAIL_COUNT", nullable = false)
    private int failCount;

    @Column(name = "LAST_LOGIN_AT")
    private LocalDateTime lastLoginAt;

    @Column(name = "CREATED_AT", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "UPDATED_AT", insertable = false)
    private LocalDateTime updatedAt;

    /** JPA 전용 기본 생성자 */
    protected User() {
    }

    /** 테스트 등에서 회원 객체를 만들 때 사용 */
    public User(String loginId, String passwordHash, String name, String email, Role role, Status status) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.name = name;
        this.email = email;
        this.role = role;
        this.status = status;
    }

    // ===== 비즈니스 메서드 =====
    // setter 대신 의미 있는 메서드로만 상태를 바꿈.
    // 트랜잭션 안에서 값이 바뀌면 JPA 가 변경 감지(Dirty Checking)로 UPDATE 를 자동 실행.

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    /** 로그인 성공: 실패 횟수 초기화, 마지막 로그인 일시 갱신 */
    public void loginSucceeded() {
        this.failCount = 0;
        this.lastLoginAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /** 로그인 실패: 실패 횟수 + 1, 한도에 도달하면 잠금 */
    public void loginFailed() {
        this.failCount++;
        if (this.failCount >= MAX_FAIL_COUNT) {
            this.status = Status.LOCKED;
        }
        this.updatedAt = LocalDateTime.now();
    }

    /** 관리자가 잠금 해제: 상태를 ACTIVE 로, 실패 횟수 초기화 (잠긴 계정만 해제됨) */
    public boolean unlock() {
        if (status != Status.LOCKED) {
            return false;
        }
        this.status = Status.ACTIVE;
        this.failCount = 0;
        this.updatedAt = LocalDateTime.now();
        return true;
    }

    // ===== getter =====

    public Long getId() { return id; }
    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public LocalDate getBirthDate() { return birthDate; }
    public String getGender() { return gender; }
    public Role getRole() { return role; }
    public Status getStatus() { return status; }
    public int getFailCount() { return failCount; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public enum Role { USER, ADMIN }

    public enum Status { ACTIVE, LOCKED, WITHDRAWN }
}
