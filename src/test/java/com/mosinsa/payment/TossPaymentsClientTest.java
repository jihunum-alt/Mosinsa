package com.mosinsa.payment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 토스 서버 대신 가짜 서버(MockRestServiceServer)로 요청 모양과 응답 해석을 확인 */
class TossPaymentsClientTest {

    static final String SECRET = "test_sk_dummy";
    static final String DONE = """
            {"paymentKey":"pk_123","orderId":"MS20261214-ABC","status":"DONE","method":"카드",
             "totalAmount":32000,"balanceAmount":32000,"approvedAt":"2026-12-14T15:40:49+09:00",
             "card":{"issuerCode":"41","acquirerCode":"41","number":"43301234****123*","installmentPlanMonths":3,
                     "approveNo":"00012345","cardType":"신용"},
             "receipt":{"url":"https://dashboard.tosspayments.com/receipt"},"unknownField":"무시됨"}
            """;

    MockRestServiceServer server;
    TossPaymentsClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TossPaymentsClient(builder, new TossProperties("test_ck_dummy", SECRET, "https://api.tosspayments.com"));
    }

    static String basic() {
        return "Basic " + Base64.getEncoder().encodeToString((SECRET + ":").getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void confirmSendsSecretKeyAndIdempotencyKey() {
        server.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", basic()))                    // 시크릿키 + ":" 를 base64
                .andExpect(header("Idempotency-Key", "confirm-MS20261214-ABC"))
                .andExpect(content().json("{\"paymentKey\":\"pk_123\",\"orderId\":\"MS20261214-ABC\",\"amount\":32000}", true))
                .andRespond(withSuccess(DONE, MediaType.APPLICATION_JSON));

        TossPayment p = client.confirm("pk_123", "MS20261214-ABC", 32000);

        assertThat(p.status()).isEqualTo("DONE");
        assertThat(p.card().issuerCode()).isEqualTo("41");
        assertThat(CardCompanies.name(p.card().issuerCode())).isEqualTo("신한");
        assertThat(p.card().installmentPlanMonths()).isEqualTo(3);
        assertThat(p.approvedAtKst()).isEqualTo(LocalDateTime.of(2026, 12, 14, 15, 40, 49));
        assertThat(p.receipt().url()).contains("receipt");
        server.verify();
    }

    @Test
    void fullCancelSendsNoAmount() {
        server.expect(requestTo("https://api.tosspayments.com/v1/payments/pk_123/cancel"))
                .andExpect(header("Idempotency-Key", "cancel-1-0-32000"))
                .andExpect(content().json("{\"cancelReason\":\"고객 변심\"}", true))   // cancelAmount 없음 = 전액
                .andRespond(withSuccess(DONE.replace("\"DONE\"", "\"CANCELED\""), MediaType.APPLICATION_JSON));

        assertThat(client.cancel("pk_123", null, "고객 변심", "cancel-1-0-32000").status()).isEqualTo("CANCELED");
        server.verify();
    }

    @Test
    void partialCancelSendsAmount() {
        server.expect(requestTo("https://api.tosspayments.com/v1/payments/pk_123/cancel"))
                .andExpect(content().json("{\"cancelReason\":\"사이즈 교환 차액\",\"cancelAmount\":5000}", true))
                .andRespond(withSuccess(DONE, MediaType.APPLICATION_JSON));

        client.cancel("pk_123", 5000L, "사이즈 교환 차액", "k");
        server.verify();
    }

    @Test
    void errorBecomesTossPaymentException() {
        server.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"REJECT_CARD_COMPANY\",\"message\":\"카드사에서 거절했습니다.\"}"));

        assertThatThrownBy(() -> client.confirm("pk", "MS1", 1000))
                .isInstanceOfSatisfying(TossPaymentException.class, e -> {
                    assertThat(e.getHttpStatus()).isEqualTo(403);
                    assertThat(e.getCode()).isEqualTo("REJECT_CARD_COMPANY");
                    assertThat(e.getMessage()).isEqualTo("카드사에서 거절했습니다.");
                });
    }
}
