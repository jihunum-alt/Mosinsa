package com.mosinsa.address;

import com.mosinsa.order.DeliveryInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AddressServiceTest {

    UserAddressRepository repository = mock(UserAddressRepository.class);
    AddressService service = new AddressService(repository);

    static final DeliveryInfo INFO = DeliveryInfo.of("김민준", "010-1111-0001", "04524", "서울 중구", "101호", null);

    static UserAddress slot(int no) {
        return new UserAddress(1L, no, "배송지 " + no, INFO);
    }

    @Test
    void usesFirstEmptySlotAndDefaultLabel() {
        given(repository.findByUserIdOrderBySlotNo(1L)).willReturn(List.of(slot(1), slot(3)));   // 2번을 지운 상태
        service.add(1L, " ", INFO);

        ArgumentCaptor<UserAddress> saved = ArgumentCaptor.forClass(UserAddress.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getSlotNo()).isEqualTo(2);
        assertThat(saved.getValue().getLabel()).isEqualTo("배송지 2");
    }

    @Test
    void fourthAddressIsRejected() {
        given(repository.findByUserIdOrderBySlotNo(1L)).willReturn(List.of(slot(1), slot(2), slot(3)));
        assertThatThrownBy(() -> service.add(1L, "집", INFO)).hasMessageContaining("3개까지");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void badInputAndSimultaneousAddAreRejected() {
        assertThatThrownBy(() -> service.add(1L, "집", DeliveryInfo.of("김민준", "010-1111-0001", "1", "서울", null, null)))
                .hasMessageContaining("우편번호");
        assertThatThrownBy(() -> service.add(1L, "가".repeat(21), INFO)).hasMessageContaining("20자");
        given(repository.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("UK"));
        assertThatThrownBy(() -> service.add(1L, "집", INFO)).isInstanceOf(IllegalArgumentException.class);
    }
}
