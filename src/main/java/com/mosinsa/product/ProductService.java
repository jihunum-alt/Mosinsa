package com.mosinsa.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)   // 조회만 하므로 읽기 전용 (변경 감지 생략 → 조금 더 가벼움)
public class ProductService {

    /** 목록에 보여줄 상태: 판매중 + 품절 (숨김 HIDDEN 은 제외) */
    private static final Set<Product.Status> VISIBLE = Set.of(Product.Status.ON_SALE, Product.Status.SOLD_OUT);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** category 가 null 이면 전체 상품 */
    public List<Product> findProducts(Category category) {
        if (category == null) {
            return productRepository.findByStatusInOrderByCreatedAtDescIdDesc(VISIBLE);
        }
        return productRepository.findByCategoryAndStatusInOrderByCreatedAtDescIdDesc(category, VISIBLE);
    }

    /** 상세 페이지 상품 (없거나 숨김이면 empty) */
    public Optional<Product> findProduct(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return productRepository.findByIdAndStatusIn(id, VISIBLE);
    }

    /** 같은 카테고리의 다른 상품 (최대 4개) */
    public List<Product> findRelated(Product product) {
        return productRepository.findTop4ByCategoryAndStatusInAndIdNotOrderByCreatedAtDescIdDesc(
                product.getCategory(), VISIBLE, product.getId());
    }
}
