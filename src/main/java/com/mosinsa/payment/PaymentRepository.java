package com.mosinsa.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** 주문의 가장 최근 결제 */
    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);

    /**
     * 결제 한 건을 잠그고 가져오기 (SELECT ... FOR UPDATE)
     *   승인/취소를 동시에 두 번 처리하지 않게 하려고 사용 (새로고침, 버튼 두 번 클릭 등)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);
}
