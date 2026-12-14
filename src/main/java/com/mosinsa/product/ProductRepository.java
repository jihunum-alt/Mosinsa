package com.mosinsa.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /*
     * 주의: @Modifying(clearAutomatically = true) 를 쓰면 안 됨
     *   이 쿼리 뒤에 JPA 가 기억하던 엔티티를 모두 잊어버려서(clear), 같은 트랜잭션에서 바꾼
     *   결제/주문 상태(PAID 등)가 DB 에 저장되지 않음 (실제 DB 테스트에서 발견)
     *   flushAutomatically 는 쿼리 전에 앞의 변경을 먼저 DB 에 보내는 것이라 괜찮음
     */

    /**
     * 재고 줄이기 (결제 승인 시)
     *   재고가 충분할 때만 줄어들고, 줄어든 줄 수(0 또는 1)를 돌려줌
     *   "확인 후 줄이기"를 한 문장으로 해서, 두 사람이 동시에 마지막 1개를 사도 재고가 음수가 되지 않음
     */
    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.stockQty = p.stockQty - :qty where p.id = :id and p.stockQty >= :qty")
    int decreaseStock(@Param("id") Long id, @Param("qty") int qty);

    /** 재고 되돌리기 (전체 취소 시) */
    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.stockQty = p.stockQty + :qty where p.id = :id")
    int increaseStock(@Param("id") Long id, @Param("qty") int qty);
}
