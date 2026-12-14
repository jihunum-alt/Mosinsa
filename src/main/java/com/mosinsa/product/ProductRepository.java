package com.mosinsa.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * 카테고리별 상품 (최신 등록순)
     * SELECT ... FROM PRODUCTS WHERE CATEGORY = ? AND STATUS IN (?, ?) ORDER BY CREATED_AT DESC, PRODUCT_ID DESC
     */
    List<Product> findByCategoryAndStatusInOrderByCreatedAtDescIdDesc(Category category,
                                                                    Collection<Product.Status> statuses);

    /** 같은 이름의 상품이 이미 있는지 (CSV 적재 시 중복 방지) */
    boolean existsByName(String name);

    /** 상세 페이지용: 보이는 상태의 상품 1개 (숨김 상품은 찾지 않음) */
    Optional<Product> findByIdAndStatusIn(Long id, Collection<Product.Status> statuses);

    /** 상세 페이지 하단 "같은 카테고리 상품" (자기 자신 제외, 최대 4개) */
    List<Product> findTop4ByCategoryAndStatusInAndIdNotOrderByCreatedAtDescIdDesc(Category category,
                                                                                Collection<Product.Status> statuses,
                                                                                Long excludeId);

    /** 전체 상품 (최신 등록순) */
    List<Product> findByStatusInOrderByCreatedAtDescIdDesc(Collection<Product.Status> statuses);
}
