package com.mosinsa.controller;

import com.mosinsa.address.AddressService;
import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.user.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 내정보 (로그인한 회원만, 항상 세션의 회원 번호로만 조회 → 남의 정보는 볼 수 없음)
 *
 *   GET  /my/info.do           : 내 정보 + 배송지 목록
 *   POST /my/address/add.do    : 배송지 등록 (최대 3개)
 *   POST /my/address/delete.do : 배송지 삭제
 */
@Controller
@RequestMapping("/my")
public class MyPageCon {

    private static final String LOGIN = "redirect:/login.do?guest=member";
    private static final String MY_PAGE = "redirect:/my/info.do";

    private final UserRepository userRepository;
    private final AddressService addressService;

    public MyPageCon(UserRepository userRepository, AddressService addressService) {
        this.userRepository = userRepository;
        this.addressService = addressService;
    }

    @GetMapping("/info.do")
    public String info(HttpSession session, Model model) {
        Long userId = OrderCon.loginUserId(session);
        if (userId == null) {
            return LOGIN;
        }
        model.addAttribute("user", userRepository.findById(userId).orElseThrow());
        model.addAttribute("addresses", addressService.list(userId));
        model.addAttribute("maxAddresses", AddressService.MAX_ADDRESSES);
        return "my/info";
    }

    @PostMapping("/address/add.do")
    public String add(@RequestParam(value = "label", required = false) String label,
                      @RequestParam(value = "receiverName", required = false) String receiverName,
                      @RequestParam(value = "receiverPhone", required = false) String receiverPhone,
                      @RequestParam(value = "zipCode", required = false) String zipCode,
                      @RequestParam(value = "address", required = false) String address,
                      @RequestParam(value = "addressDetail", required = false) String addressDetail,
                      HttpSession session, RedirectAttributes flash) {
        Long userId = OrderCon.loginUserId(session);
        if (userId == null) {
            return LOGIN;
        }
        DeliveryInfo info = DeliveryInfo.of(receiverName, receiverPhone, zipCode, address, addressDetail, null);
        try {
            addressService.add(userId, label, info);
            flash.addFlashAttribute("notice", "배송지를 저장했어요.");
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
            flash.addFlashAttribute("input", info);      // 입력한 내용은 지우지 않고 다시 보여줌
            flash.addFlashAttribute("inputLabel", label);
        }
        return MY_PAGE;
    }

    @PostMapping("/address/delete.do")
    public String delete(@RequestParam("addressId") Long addressId, HttpSession session, RedirectAttributes flash) {
        Long userId = OrderCon.loginUserId(session);
        if (userId == null) {
            return LOGIN;
        }
        boolean deleted = addressService.delete(userId, addressId);
        flash.addFlashAttribute(deleted ? "notice" : "error",
                deleted ? "배송지를 삭제했어요." : "배송지를 찾을 수 없어요.");
        return MY_PAGE;
    }
}
