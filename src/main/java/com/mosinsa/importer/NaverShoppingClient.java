package com.mosinsa.importer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * 네이버 쇼핑 검색 API 호출
 *   문서: https://developers.naver.com/docs/serviceapi/search/shopping/shopping.md
 *   하루 25,000회까지 무료, 한 번에 최대 100개
 */
public class NaverShoppingClient {

    private static final String API_URL = "https://openapi.naver.com/v1/search/shop.json";

    private final String clientId;
    private final String clientSecret;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public NaverShoppingClient(String clientId, String clientSecret) {
        if (clientId == null || clientId.isBlank() || clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalStateException(
                    "환경변수 NAVER_CLIENT_ID, NAVER_CLIENT_SECRET 을 설정하세요. (네이버 개발자센터에서 발급)");
        }
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    /**
     * 상품 검색
     * @param query   검색어 (예: "반팔 티셔츠")
     * @param display 가져올 개수 (1~100)
     */
    public List<Item> search(String query, int display) throws IOException, InterruptedException {
        String url = API_URL
                + "?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&display=" + Math.max(1, Math.min(display, 100))
                + "&start=1"
                + "&sort=sim"                        // 정확도순
                + "&exclude=used:rental:cbshop";     // 중고, 렌탈, 해외직구 제외

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("X-Naver-Client-Id", clientId)
                .header("X-Naver-Client-Secret", clientSecret)
                .GET()
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("네이버 API 오류 (HTTP " + response.statusCode() + "): " + response.body());
        }
        return parse(response.body());
    }

    /** API 응답 JSON → 상품 목록 (테스트에서도 사용) */
    List<Item> parse(String json) throws IOException {
        Response body = mapper.readValue(json, Response.class);
        return body.items() == null ? List.of() : body.items();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(int total, int start, int display, List<Item> items) {
    }

    /**
     * 네이버가 돌려주는 상품 1개
     *   title 에는 검색어 강조용 <b> 태그가 섞여 있음
     *   lprice 는 최저가 (문자열)
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String title, String link, String image, String lprice, String hprice,
                       String mallName, String productId, String productType,
                       String brand, String maker,
                       String category1, String category2, String category3, String category4) {
    }
}
