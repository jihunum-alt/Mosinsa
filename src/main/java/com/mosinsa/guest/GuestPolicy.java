package com.mosinsa.guest;

import jakarta.servlet.http.HttpSession;

import java.time.Clock;
import java.time.Duration;

/**
 * 비로그인(게스트) 이용 규칙
 *
 *   - 최대 30분까지 이용 (MAX_TIME)
 *   - 10분마다 "계속 이용하시겠습니까?" 확인 (CHECK_EVERY)
 *   - 확인 창이 뜬 뒤 60초 안에 "예"를 안 누르면 "아니요"로 봄 (ANSWER_TIME)
 *
 * 시각은 세션에 숫자(밀리초)로 저장하고, 판단은 항상 서버에서 함
 *   → 브라우저 시계를 바꾸거나 화면 JS 를 지워도 시간을 늘릴 수 없음
 *
 *   시작 0분 ── 10분 확인(예) ── 20분 확인(예) ── 30분 끝 (로그인 화면으로)
 */
public final class GuestPolicy {

    public static final Duration MAX_TIME = Duration.ofMinutes(30);
    public static final Duration CHECK_EVERY = Duration.ofMinutes(10);
    public static final Duration ANSWER_TIME = Duration.ofSeconds(60);

    /** 세션 키: 비로그인 시작 시각 / 마지막으로 "예"를 누른 시각 (둘 다 epoch 밀리초) */
    public static final String ATTR_STARTED_AT = "guestStartedAt";
    public static final String ATTR_CONFIRMED_AT = "guestConfirmedAt";

    /**
     * 실제 시계를 쓰는 기본 규칙 (테스트는 시계를 고정한 객체를 따로 만듦)
     *
     * 직접 확인할 때 30분을 기다리지 않도록 JVM 옵션으로 시간을 줄일 수 있음 (기본값은 위의 30분/10분/60초)
     *   -Dmosinsa.guest.max-seconds=90 -Dmosinsa.guest.check-seconds=30 -Dmosinsa.guest.answer-seconds=15
     *   (IntelliJ: 실행 구성 편집 → VM 옵션)
     */
    public static final GuestPolicy SYSTEM = new GuestPolicy(Clock.systemUTC(),
            seconds("mosinsa.guest.max-seconds", MAX_TIME),
            seconds("mosinsa.guest.check-seconds", CHECK_EVERY),
            seconds("mosinsa.guest.answer-seconds", ANSWER_TIME));

    private static Duration seconds(String property, Duration defaultValue) {
        String value = System.getProperty(property);
        return value == null || value.isBlank() ? defaultValue : Duration.ofSeconds(Long.parseLong(value.trim()));
    }

    /** 지금 비로그인 이용 상태 */
    public enum State {
        /** 비로그인 세션이 아님 */
        NONE,
        /** 이용 중 */
        ACTIVE,
        /** "계속 이용하시겠습니까?"에 답할 시간 (이 동안은 화면도 계속 볼 수 있음) */
        ASKING,
        /** 확인 창에 60초 동안 답이 없음 → 종료 */
        NO_ANSWER,
        /** 30분이 지남 → 종료 */
        EXPIRED
    }

    /**
     * @param promptInSeconds 다음 확인 창까지 남은 초 (0 = 지금 확인 중, -1 = 남은 확인 없음)
     * @param answerInSeconds 확인 창에 답할 수 있는 남은 초 (확인 중일 때만 의미 있음)
     * @param endsInSeconds   30분 끝까지 남은 초
     */
    public record Status(State state, long promptInSeconds, long answerInSeconds, long endsInSeconds) {

        public boolean canUse() {
            return state == State.ACTIVE || state == State.ASKING;
        }
    }

    private final Clock clock;
    private final Duration maxTime;
    private final Duration checkEvery;
    private final Duration answerTime;

    /** 기본 시간(30분/10분/60초) 규칙 */
    public GuestPolicy(Clock clock) {
        this(clock, MAX_TIME, CHECK_EVERY, ANSWER_TIME);
    }

    public GuestPolicy(Clock clock, Duration maxTime, Duration checkEvery, Duration answerTime) {
        this.clock = clock;
        this.maxTime = maxTime;
        this.checkEvery = checkEvery;
        this.answerTime = answerTime;
    }

    /** 확인 창에 답할 수 있는 시간(초) - 화면 문구용 */
    public long answerSeconds() {
        return answerTime.toSeconds();
    }

    /** 비로그인 시작 */
    public void start(HttpSession session) {
        long now = clock.millis();
        session.setAttribute(ATTR_STARTED_AT, now);
        session.setAttribute(ATTR_CONFIRMED_AT, now);
    }

    public static boolean isGuest(HttpSession session) {
        return session != null && session.getAttribute(ATTR_STARTED_AT) instanceof Long;
    }

    /** 로그인하면 비로그인 정보는 지움 */
    public static void clear(HttpSession session) {
        if (session != null) {
            session.removeAttribute(ATTR_STARTED_AT);
            session.removeAttribute(ATTR_CONFIRMED_AT);
        }
    }

    public Status status(HttpSession session) {
        if (!isGuest(session) || !(session.getAttribute(ATTR_CONFIRMED_AT) instanceof Long confirmedAt)) {
            return new Status(State.NONE, -1, 0, 0);
        }
        long now = clock.millis();
        long startedAt = (Long) session.getAttribute(ATTR_STARTED_AT);
        long endAt = startedAt + maxTime.toMillis();
        long promptAt = confirmedAt + checkEvery.toMillis();
        long answerUntil = promptAt + answerTime.toMillis();
        boolean morePrompts = promptAt < endAt;   // 20분에 "예"를 누르면 다음 확인(30분) 전에 끝나므로 확인 없음

        if (now >= endAt) {
            return new Status(State.EXPIRED, -1, 0, 0);
        }
        long endsIn = seconds(endAt - now);
        if (morePrompts && now >= answerUntil) {
            return new Status(State.NO_ANSWER, -1, 0, endsIn);
        }
        if (morePrompts && now >= promptAt) {
            return new Status(State.ASKING, 0, seconds(answerUntil - now), endsIn);
        }
        return new Status(State.ACTIVE, morePrompts ? seconds(promptAt - now) : -1, 0, endsIn);
    }

    /**
     * "예" 누름: 확인 중(ASKING)일 때만 받아들임
     *   미리 눌러서 확인을 건너뛰는 것은 안 됨 → 그때는 상태만 그대로 돌려줌
     *   (다른 탭에서 이미 "예"를 누른 경우도 여기로 와서 바뀌는 것 없이 끝남)
     */
    public Status confirm(HttpSession session) {
        Status current = status(session);
        if (current.state() == State.ASKING) {
            session.setAttribute(ATTR_CONFIRMED_AT, clock.millis());
            return status(session);
        }
        return current;
    }

    /**
     * 비회원이 주문을 만들면 "예"를 누른 것과 같게 봄 (결제 도중에 확인 창이 뜨지 않게)
     *   30분 제한은 늘어나지 않음
     */
    public void keepUsing(HttpSession session) {
        if (status(session).canUse()) {
            session.setAttribute(ATTR_CONFIRMED_AT, clock.millis());
        }
    }

    /** 밀리초 → 초 (올림: 0.2초 남았으면 1초로) */
    private static long seconds(long millis) {
        return Math.max(0, (millis + 999) / 1000);
    }
}
