package com.mosinsa.address;

import com.mosinsa.order.DeliveryInfo;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 회원 배송지 등록 / 조회 / 삭제 (한 회원당 최대 3개)
 *   모든 기능이 userId 를 같이 받아서, 다른 회원의 배송지는 보거나 지울 수 없음
 */
@Service
public class AddressService {

    public static final int MAX_ADDRESSES = 3;
    private static final int MAX_LABEL = 20;

    private final UserAddressRepository repository;

    public AddressService(UserAddressRepository repository) {
        this.repository = repository;
    }

    public List<UserAddress> list(Long userId) {
        return repository.findByUserIdOrderBySlotNo(userId);
    }

    /**
     * 배송지 등록 (비어 있는 자리 1~3 중 가장 앞에 저장)
     * @throws IllegalArgumentException 잘못된 입력 / 이미 3개 (메시지는 화면에 보여줌)
     */
    public void add(Long userId, String label, DeliveryInfo info) {
        info.validate();
        Set<Integer> used = list(userId).stream().map(UserAddress::getSlotNo).collect(Collectors.toSet());
        int slot = 1;
        while (used.contains(slot)) {
            slot++;
        }
        if (slot > MAX_ADDRESSES) {
            throw new IllegalArgumentException("배송지는 " + MAX_ADDRESSES + "개까지 저장할 수 있어요. 하나를 삭제한 뒤 등록해 주세요.");
        }
        String name = label == null || label.isBlank() ? "배송지 " + slot : label.strip();
        if (name.length() > MAX_LABEL) {
            throw new IllegalArgumentException("배송지 이름은 " + MAX_LABEL + "자 이내로 입력해 주세요.");
        }
        try {
            repository.saveAndFlush(new UserAddress(userId, slot, name, info));
        } catch (DataIntegrityViolationException e) {
            // 거의 동시에 두 번 등록해서 같은 자리를 쓰려고 함 → DB 의 UNIQUE 제약이 막음
            throw new IllegalArgumentException("배송지를 저장하지 못했어요. 목록을 확인하고 다시 시도해 주세요.");
        }
    }

    /** @return 삭제했으면 true (없는 번호이거나 내 배송지가 아니면 false) */
    public boolean delete(Long userId, Long addressId) {
        return repository.deleteByIdAndUserId(addressId, userId) > 0;
    }
}
