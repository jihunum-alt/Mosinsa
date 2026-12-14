package com.mosinsa.importer;

import com.mosinsa.product.Category;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * [1단계] 네이버 쇼핑 API → CSV 파일 (외장하드)
 *
 * 실행:  ./gradlew collectProducts
 *        (개수 바꾸기: ./gradlew collectProducts --args="30")
 *
 * 필요한 환경변수
 *   NAVER_CLIENT_ID, NAVER_CLIENT_SECRET : 네이버 개발자센터에서 발급
 *   MOSINSA_DATA_DIR (선택)              : 저장 폴더 (기본: /Volumes/jihundata/mosinsa-data)
 *
 * 결과: /Volumes/jihundata/mosinsa-data/products_20261121_153000.csv
 */
public class ProductCollector {

    static final String DEFAULT_DATA_DIR = "/Volumes/jihundata/mosinsa-data";

    /** 카테고리별 검색어 */
    static final Map<Category, String> KEYWORDS = Map.of(
            Category.SHORT_SLEEVE, "반팔 티셔츠",
            Category.LONG_SLEEVE, "긴팔 티셔츠",
            Category.PANTS, "면바지",
            Category.SWEATER, "니트 스웨터",
            Category.JACKET, "자켓",
            Category.FIELD_JACKET, "야상 자켓",
            Category.DRESS, "원피스",
            Category.JEANS, "청바지"
    );

    public static void main(String[] args) throws Exception {
        int perCategory = args.length > 0 ? Integer.parseInt(args[0]) : 20;

        Path dataDir = Path.of(envOr("MOSINSA_DATA_DIR", DEFAULT_DATA_DIR));
        checkDrive(dataDir);

        NaverShoppingClient client = new NaverShoppingClient(
                System.getenv("NAVER_CLIENT_ID"), System.getenv("NAVER_CLIENT_SECRET"));

        List<ProductCsv.Row> rows = new ArrayList<>();
        for (Category category : Category.values()) {
            String keyword = KEYWORDS.get(category);
            List<NaverShoppingClient.Item> items = client.search(keyword, perCategory);
            List<ProductCsv.Row> converted = toRows(category, items);
            rows.addAll(converted);
            System.out.printf("%-6s (%s) : %d개 수집%n", category.getLabel(), keyword, converted.size());
            Thread.sleep(200);   // API 에 부담 주지 않게 잠깐 쉬기
        }

        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path file = dataDir.resolve("products_" + stamp + ".csv");
        ProductCsv.write(file, rows);

        System.out.println();
        System.out.println("총 " + rows.size() + "개 저장 → " + file);
        System.out.println("DB에 넣기: ./gradlew importProducts --args=\"" + file + "\"");
    }

    /** 네이버 결과 → CSV 행 (의류가 아닌 상품, 가격 없는 상품, 중복은 제외) */
    static List<ProductCsv.Row> toRows(Category category, List<NaverShoppingClient.Item> items) {
        List<ProductCsv.Row> rows = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (NaverShoppingClient.Item item : items) {
            if (!"패션의류".equals(item.category1())) continue;   // 신발, 잡화 등 제외
            long price = parsePrice(item.lprice());
            if (price <= 0) continue;
            if (item.productId() != null && !seen.add(item.productId())) continue;

            String name = cut(cleanTitle(item.title()), 200);
            if (name.isBlank()) continue;

            rows.add(new ProductCsv.Row(
                    category,
                    name,
                    cut(firstNonBlank(item.brand(), item.maker(), item.mallName()), 100),
                    price,
                    cut(item.image(), 500),
                    item.mallName(),
                    item.productId(),
                    item.link()));
        }
        return rows;
    }

    /** "<b>반팔</b> 티셔츠 &amp; 셔츠" → "반팔 티셔츠 & 셔츠" */
    static String cleanTitle(String title) {
        if (title == null) return "";
        return title.replaceAll("<[^>]+>", "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static long parsePrice(String s) {
        try {
            return s == null || s.isBlank() ? 0 : Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
    }

    static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static String envOr(String key, String fallback) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? fallback : v;
    }

    /** 외장하드가 연결되어 있는지 확인 (연결 안 됐는데 /Volumes 아래에 폴더를 만들면 내장 디스크에 저장됨) */
    static void checkDrive(Path dataDir) {
        if (dataDir.startsWith("/Volumes")) {
            Path volume = dataDir.subpath(0, 2);              // Volumes/jihundata
            Path root = Path.of("/").resolve(volume);
            if (!Files.isDirectory(root)) {
                throw new IllegalStateException("외장하드가 연결되어 있지 않습니다: " + root);
            }
        }
    }
}
