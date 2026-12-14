package com.mosinsa.importer;

import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * 네이버 API 응답 파싱 → CSV 쓰기/읽기 → DB 적재 흐름 테스트 (네트워크, DB 없이)
 */
class ImporterTest {

    /** 실제 네이버 쇼핑 API 응답 형식 */
    static final String SAMPLE_JSON = """
            {
              "lastBuildDate": "Sat, 21 Nov 2026 15:00:00 +0900",
              "total": 1234, "start": 1, "display": 4,
              "items": [
                {"title": "오버핏 <b>반팔</b> 티셔츠, 블랙 &amp; 화이트",
                 "link": "https://search.shopping.naver.com/catalog/111",
                 "image": "https://shopping-phinf.pstatic.net/main_111/111.jpg",
                 "lprice": "19900", "hprice": "", "mallName": "어반랩",
                 "productId": "111", "productType": "1",
                 "brand": "URBAN LAB", "maker": "",
                 "category1": "패션의류", "category2": "남성의류", "category3": "티셔츠", "category4": ""},
                {"title": "\\"베이직\\" <b>반팔</b>티",
                 "link": "https://smartstore.naver.com/x/222",
                 "image": "https://shopping-phinf.pstatic.net/main_222/222.jpg",
                 "lprice": "9900", "hprice": "", "mallName": "베이직샵",
                 "productId": "222", "productType": "2",
                 "brand": "", "maker": "",
                 "category1": "패션의류", "category2": "여성의류", "category3": "티셔츠", "category4": ""},
                {"title": "<b>반팔</b> 티셔츠 디자인 운동화",
                 "link": "https://x", "image": "https://y", "lprice": "50000", "hprice": "",
                 "mallName": "슈즈", "productId": "333", "productType": "2", "brand": "", "maker": "",
                 "category1": "패션잡화", "category2": "신발", "category3": "", "category4": ""},
                {"title": "가격 없는 상품", "link": "https://x", "image": "https://y", "lprice": "",
                 "hprice": "", "mallName": "몰", "productId": "444", "productType": "1", "brand": "", "maker": "",
                 "category1": "패션의류", "category2": "", "category3": "", "category4": "", "newField": "무시"}
              ]
            }
            """;

    @Test
    void parseAndConvertNaverResponse() throws Exception {
        NaverShoppingClient client = new NaverShoppingClient("id", "secret");
        List<NaverShoppingClient.Item> items = client.parse(SAMPLE_JSON);
        assertThat(items).hasSize(4);

        List<ProductCsv.Row> rows = ProductCollector.toRows(Category.SHORT_SLEEVE, items);

        // 패션잡화(운동화)와 가격 없는 상품은 빠짐
        assertThat(rows).hasSize(2);
        ProductCsv.Row first = rows.get(0);
        assertThat(first.name()).isEqualTo("오버핏 반팔 티셔츠, 블랙 & 화이트");   // <b>, &amp; 정리
        assertThat(first.brand()).isEqualTo("URBAN LAB");
        assertThat(first.price()).isEqualTo(19900);
        assertThat(first.thumbnailUrl()).isEqualTo("https://shopping-phinf.pstatic.net/main_111/111.jpg");
        // 브랜드가 비어 있으면 판매처 이름을 브랜드로
        assertThat(rows.get(1).brand()).isEqualTo("베이직샵");
    }

    @Test
    void csvRoundTripKeepsCommasAndQuotes(@TempDir Path dir) throws Exception {
        List<ProductCsv.Row> rows = ProductCollector.toRows(Category.SHORT_SLEEVE,
                new NaverShoppingClient("id", "secret").parse(SAMPLE_JSON));
        Path file = dir.resolve("sub/products.csv");

        ProductCsv.write(file, rows);
        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertThat(text).startsWith("﻿category,name,brand,price");            // 엑셀용 BOM + 헤더
        assertThat(text).contains("\"오버핏 반팔 티셔츠, 블랙 & 화이트\"");          // 쉼표 → 따옴표로 감쌈
        assertThat(text).contains("\"\"\"베이직\"\" 반팔티\"");                     // " → ""

        assertThat(ProductCsv.read(file)).isEqualTo(rows);
    }

    @Test
    void csvWithWrongColumnsFails(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("bad.csv");
        Files.writeString(file, "category,name\nJEANS,청바지\n");
        assertThatThrownBy(() -> ProductCsv.read(file)).hasMessageContaining("칸 수");
    }

    @Test
    void importSkipsDuplicates(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("products.csv");
        ProductCsv.write(file, List.of(
                new ProductCsv.Row(Category.JEANS, "스트레이트 데님", "INDIGO", 59000, "https://img/1.jpg", "몰", "1", "https://l/1"),
                new ProductCsv.Row(Category.JEANS, "이미 있는 청바지", "INDIGO", 69000, null, "몰", "2", "https://l/2")));

        ProductRepository repo = mock(ProductRepository.class);
        given(repo.existsByName("이미 있는 청바지")).willReturn(true);

        ProductImportRunner.Result result = new ProductImportRunner(repo).importFile(file);

        assertThat(result).isEqualTo(new ProductImportRunner.Result(2, 1, 1));
        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repo, times(1)).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("스트레이트 데님");
        assertThat(saved.getValue().getCategory()).isEqualTo(Category.JEANS);
        assertThat(saved.getValue().getStatus()).isEqualTo(Product.Status.ON_SALE);
        assertThat(saved.getValue().getStockQty()).isEqualTo(ProductImportRunner.DEFAULT_STOCK);
    }

    @Test
    void missingKeysGiveClearMessage() {
        assertThatThrownBy(() -> new NaverShoppingClient(null, ""))
                .hasMessageContaining("NAVER_CLIENT_ID");
    }

    @Test
    void missingExternalDriveIsDetected() {
        assertThatThrownBy(() -> ProductCollector.checkDrive(Path.of("/Volumes/no-such-drive-xyz/data")))
                .hasMessageContaining("외장하드");
    }

    @Test
    void everyCategoryHasKeyword() {
        for (Category c : Category.values()) {
            assertThat(ProductCollector.KEYWORDS).containsKey(c);
        }
    }
}
