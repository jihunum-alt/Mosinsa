package com.mosinsa.controller;

import com.mosinsa.address.AddressService;
import com.mosinsa.address.UserAddress;
import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@WebMvcTest(MyPageCon.class)
@Import(GlobalModelAdvice.class)
class MyPageConTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean UserRepository userRepository;
    @MockitoBean AddressService addressService;

    static final DeliveryInfo INFO = DeliveryInfo.of("<b>김민준</b>", "010-1111-0001", "04524", "서울", null, null);

    @Test
    void guestIsSentToLogin() throws Exception {
        mockMvc.perform(get("/my/info.do").session(TestSessions.guest())).andExpect(redirectedUrl("/login.do?guest=member"));
        mockMvc.perform(post("/my/address/delete.do").param("addressId", "7").session(TestSessions.guest()))
                .andExpect(redirectedUrl("/login.do?guest=member"));
        verifyNoInteractions(addressService);
    }

    @Test
    void showsAddressesAndHidesFormWhenFull() throws Exception {
        given(userRepository.findById(1L)).willReturn(Optional.of(
                new User("user01", "HASH", "김민준", "user01@example.com", User.Role.USER, User.Status.ACTIVE)));
        UserAddress a = new UserAddress(1L, 1, "우리집", INFO);
        given(addressService.list(1L)).willReturn(List.of(a));
        mockMvc.perform(get("/my/info.do").session(OrderAndPaymentConTest.member()))
                .andExpect(content().string(allOf(containsString("우리집"), containsString("1 / 3"), containsString("새 배송지 등록"),
                        containsString("&lt;b&gt;김민준"), not(containsString("HASH")))));

        given(addressService.list(1L)).willReturn(List.of(a, a, a));
        mockMvc.perform(get("/my/info.do").session(OrderAndPaymentConTest.member()))
                .andExpect(content().string(allOf(containsString("모두 채웠어요"), not(containsString("새 배송지 등록")))));
    }

    @Test
    void deletesOnlyWithMyUserId() throws Exception {
        mockMvc.perform(post("/my/address/delete.do").param("addressId", "7").param("userId", "2")
                        .session(OrderAndPaymentConTest.member()))
                .andExpect(redirectedUrl("/my/info.do")).andExpect(flash().attributeExists("error"));
        verify(addressService).delete(1L, 7L);
    }
}
