package com.mosinsa.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {

    /** 주문번호로 찾기 (주문 상품까지 같이) */
    @EntityGraph(attributePaths = "items")
    Optional<ShopOrder> findByOrderNo(String orderNo);
}
