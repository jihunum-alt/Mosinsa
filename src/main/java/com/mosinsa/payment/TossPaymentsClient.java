package com.mosinsa.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 토스페이먼츠 API 호출 (서버 → 토스)
 *
 *   승인 : POST /v1/payments/confirm              {paymentKey, orderId, amount}
 *   취소 : POST /v1/payments/{paymentKey}/cancel  {cancelReason, cancelAmount(없으면 전액)}
 *
 *   인증 : Authorization: Basic base64("시크릿키:")   ← 시크릿 키 뒤에 콜론
 *   멱등키: Idempotency-Key 헤더 → 같은 키로 두 번 보내도 한 번만 처리됨 (새로고침, 재시도 대비)
 */
@Component
public class TossPaymentsClient {

    private static final Logger log = LoggerFactory.getLogger(TossPaymentsClient.class);

    private final RestClient restClient;
    private final TossProperties properties;

    public TossPaymentsClient(RestClient.Builder builder, TossProperties properties) {
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.apiUrl()).build();
    }

    /** 결제 승인 */
    public TossPayment confirm(String paymentKey, String orderId, long amount) {
        return post("/v1/payments/confirm", new ConfirmRequest(paymentKey, orderId, amount),
                "confirm-" + orderId);
    }

    /**
     * 결제 취소
     * @param cancelAmount   취소 금액 (null 이면 남은 금액 전부)
     * @param idempotencyKey 같은 취소 요청이 두 번 처리되지 않게 하는 키
     */
    public TossPayment cancel(String paymentKey, Long cancelAmount, String reason, String idempotencyKey) {
        return post("/v1/payments/" + paymentKey + "/cancel", new CancelRequest(reason, cancelAmount), idempotencyKey);
    }

    private TossPayment post(String path, Object body, String idempotencyKey) {
        try {
            // JSON 을 미리 바이트로 만들어 보냄 → Content-Length 가 붙음
            //   (객체를 그대로 넘기면 길이 없이 조각(chunked)으로 보내질 수 있는데, 이를 못 읽는 서버가 있음)
            byte[] json = JSON.writeValueAsBytes(body);
            return restClient.post()
                    .uri(path)
                    .header(HttpHeaders.AUTHORIZATION, basicAuth())
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .contentLength(json.length)
                    .body(json)
                    .retrieve()
                    .onStatus(status -> status.isError(), (request, response) -> {
                        TossError error = readError(response.getBody().readAllBytes());
                        log.warn("토스페이먼츠 오류 | {} {} | {} {}", request.getMethod(), path, error.code(), error.message());
                        throw new TossPaymentException(response.getStatusCode().value(), error.code(), error.message());
                    })
                    .body(TossPayment.class);
        } catch (ResourceAccessException e) {
            // 네트워크 오류 / 시간 초과
            throw new TossPaymentException(0, "NETWORK_ERROR", "결제 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("토스 요청 JSON 변환 실패", e);
        }
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    /** Basic base64("시크릿키:") */
    private String basicAuth() {
        String raw = properties.secretKey() + ":";
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private static TossError readError(byte[] body) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    .readValue(body, TossError.class);
        } catch (Exception e) {
            return new TossError("UNKNOWN_ERROR", "결제 처리 중 오류가 발생했습니다.");
        }
    }

    record ConfirmRequest(String paymentKey, String orderId, long amount) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)   // cancelAmount 가 null 이면 보내지 않음 → 전액 취소
    record CancelRequest(String cancelReason, Long cancelAmount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TossError(String code, String message) {
    }
}
