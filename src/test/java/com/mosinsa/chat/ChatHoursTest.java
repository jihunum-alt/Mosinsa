package com.mosinsa.chat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatHoursTest {

    /** 한국 시간으로 시계를 고정 */
    static ChatHours at(String time) {
        LocalDateTime dt = LocalDateTime.parse("2026-11-28T" + time);
        return new ChatHours(Clock.fixed(dt.atZone(ChatHours.ZONE).toInstant(), ChatHours.ZONE),
                ChatHours.DEFAULT_OPEN, ChatHours.DEFAULT_CLOSE);
    }

    @ParameterizedTest
    @CsvSource({
            "08:59:59, false",
            "09:00:00, true",
            "13:30:00, true",
            "17:59:59, true",
            "18:00:00, false",
            "23:00:00, false"
    })
    void openOnlyFrom9To18(String time, boolean open) {
        assertThat(at(time).isOpen()).isEqualTo(open);
    }

    @Test
    void labelAndCustomHours() {
        assertThat(at("10:00:00").label()).isEqualTo("매일 09:00 ~ 18:00");
        assertThat(new ChatHours(LocalTime.of(10, 0), LocalTime.of(19, 30)).label()).isEqualTo("매일 10:00 ~ 19:30");
        assertThatThrownBy(() -> new ChatHours(LocalTime.of(18, 0), LocalTime.of(9, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
