package com.mosinsa.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 토스페이먼츠 Payment 객체 중 우리가 쓰는 값만 (나머지 필드는 무시)
 *   https://docs.tosspayments.com/reference#payment-객체
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossPayment(String paymentKey, String orderId, String status, String method,
                          long totalAmount, long balanceAmount, String approvedAt,
                          Card card, Receipt receipt) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Card(String issuerCode, String number, int installmentPlanMonths, String approveNo) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Receipt(String url) {
    }

    /** "2022-06-08T15:40:49+09:00" → 한국 시간 LocalDateTime */
    public LocalDateTime approvedAtKst() {
        if (approvedAt == null || approvedAt.isBlank()) {
            return LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        }
        return OffsetDateTime.parse(approvedAt).atZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDateTime();
    }
}
