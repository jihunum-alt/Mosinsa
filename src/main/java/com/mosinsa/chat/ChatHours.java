package com.mosinsa.chat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 실시간 상담 운영 시간 (기본: 매일 09:00 ~ 18:00, 한국 시간)
 *   시간 판단은 브라우저 시계가 아니라 서버에서 함 (사용자가 PC 시계를 바꿔도 소용없음)
 *   application.yml 의 mosinsa.chat.open-time / close-time 으로 바꿀 수 있음
 */
@Component
public class ChatHours {

    public static final LocalTime DEFAULT_OPEN = LocalTime.of(9, 0);
    public static final LocalTime DEFAULT_CLOSE = LocalTime.of(18, 0);
    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    /** 기본 운영 시간 문구 (ChatHours 빈이 없는 화면 테스트에서 사용) */
    public static final String DEFAULT_LABEL = label(DEFAULT_OPEN, DEFAULT_CLOSE);

    private final Clock clock;
    private final LocalTime open;
    private final LocalTime close;

    /** 스프링이 쓰는 생성자: 설정값이 없으면 09:00 ~ 18:00 */
    @Autowired
    public ChatHours(@Value("${mosinsa.chat.open-time:09:00}") LocalTime open,
                     @Value("${mosinsa.chat.close-time:18:00}") LocalTime close) {
        this(Clock.system(ZONE), open, close);
    }

    /** 테스트에서 원하는 시각으로 고정할 때 사용 */
    ChatHours(Clock clock, LocalTime open, LocalTime close) {
        if (!open.isBefore(close)) {
            throw new IllegalArgumentException("상담 시작 시간은 종료 시간보다 빨라야 합니다: " + open + " ~ " + close);
        }
        this.clock = clock;
        this.open = open;
        this.close = close;
    }

    /** 지금 상담 가능한 시간인지 (시작 시간 이상, 종료 시간 미만) */
    public boolean isOpen() {
        LocalTime now = LocalTime.now(clock.withZone(ZONE));
        return !now.isBefore(open) && now.isBefore(close);
    }

    /** 화면에 보여줄 문구 (예: 매일 09:00 ~ 18:00) */
    public String label() {
        return label(open, close);
    }

    private static String label(LocalTime open, LocalTime close) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("HH:mm");
        return "매일 " + open.format(f) + " ~ " + close.format(f);
    }
}
