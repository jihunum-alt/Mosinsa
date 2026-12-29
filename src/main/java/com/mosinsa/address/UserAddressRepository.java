package com.mosinsa.address;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface UserAddressRepository extends JpaRepository<UserAddress, Long> {

    List<UserAddress> findByUserIdOrderBySlotNo(Long userId);

    /** 내 배송지만 삭제 (다른 회원의 배송지 번호를 넣으면 0건) */
    @Transactional
    long deleteByIdAndUserId(Long id, Long userId);
}
