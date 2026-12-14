package com.mosinsa.user;

/**
 * 로그인 결과
 *   성공: user 가 있고 failReason 은 null
 *   실패: user 는 null 이고 failReason 이 있음
 *
 * 예외 대신 결과 객체로 돌려주는 이유:
 *   @Transactional 메서드에서 RuntimeException 을 던지면 롤백되어
 *   FAIL_COUNT 증가와 LOGIN_HISTORY 기록이 저장되지 않기 때문
 */
public record LoginResult(User user, LoginFailReason failReason) {

    public static LoginResult success(User user) {
        return new LoginResult(user, null);
    }

    public static LoginResult failure(LoginFailReason reason) {
        return new LoginResult(null, reason);
    }

    public boolean isSuccess() {
        return failReason == null;
    }

    public String message() {
        return failReason == null ? null : failReason.getMessage();
    }
}
