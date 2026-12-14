package com.mosinsa.importer;

import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * [2단계] CSV 파일 (외장하드) → PRODUCTS 테이블
 *
 * 실행:  ./gradlew importProducts --args="/Volumes/jihundata/mosinsa-data/products_xxx.csv"
 *        (DB_PASSWORD 환경변수 필요)
 *
 * import 프로필일 때만 동작하고, 웹서버(Tomcat)는 띄우지 않음 (application-import.yml)
 * 같은 이름의 상품이 이미 있으면 건너뜀 → 같은 파일을 두 번 넣어도 중복되지 않음
 */
@Component
@Profile("import")
public class ProductImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductImportRunner.class);

    /** 수집 데이터에는 재고 정보가 없어서 기본값으로 넣음 */
    static final int DEFAULT_STOCK = 100;

    private final ProductRepository productRepository;

    public ProductImportRunner(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        List<String> files = args.getNonOptionArgs();
        if (files.isEmpty()) {
            throw new IllegalArgumentException("CSV 파일 경로를 넘겨주세요. 예) ./gradlew importProducts --args=\"/Volumes/jihundata/mosinsa-data/products_xxx.csv\"");
        }
        for (String f : files) {
            importFile(Path.of(f));
        }
    }

    // 한 줄씩 save (각각 별도 트랜잭션) → 중간에 오류가 나도 앞서 넣은 상품은 남음
    public Result importFile(Path file) throws Exception {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("파일이 없습니다: " + file);
        }

        List<ProductCsv.Row> rows = ProductCsv.read(file);
        int inserted = 0;
        int skipped = 0;
        for (ProductCsv.Row row : rows) {
            if (productRepository.existsByName(row.name())) {
                skipped++;
                continue;
            }
            productRepository.save(new Product(
                    row.name(), row.brand(), row.category(), row.price(), null,
                    DEFAULT_STOCK, row.thumbnailUrl(), Product.Status.ON_SALE));
            inserted++;
        }

        Result result = new Result(rows.size(), inserted, skipped);
        log.info("CSV 적재 완료: {} → 전체 {}개 중 {}개 추가, {}개 중복이라 건너뜀",
                file.getFileName(), result.total(), result.inserted(), result.skipped());
        return result;
    }

    public record Result(int total, int inserted, int skipped) {
    }
}
