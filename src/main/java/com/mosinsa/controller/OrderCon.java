package com.mosinsa.controller;

import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.order.OrderService;
import com.mosinsa.order.ShopOrder;
import com.mosinsa.payment.PaymentRepository;
import com.mosinsa.payment.TossProperties;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 주문 (로그인한 회원만, 비로그인은 둘러보기만)
 *
 *   GET  /order/checkout.do?productId=&size=&qty=  : 주문서 (상세 페이지 "바로 구매")
 *   POST /order/create.do                          : 주문 만들기 → 결제창에 넘길 값 (JSON)
 *   GET  /order/complete.do?orderNo=               : 주문 완료 화면
 */
@Controller
@RequestMapping("/order")
public class OrderCon {

    private final OrderService orderService;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final TossProperties toss;

    public OrderCon(OrderService orderService, PaymentRepository paymentRepository,
                    UserRepository userRepository, TossProperties toss) {
        this.orderService = orderService;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.toss = toss;
    }

    /** 로그인한 회원 번호 (비로그인이면 null) */
    static Long loginUserId(HttpSession session) {
        return session != null && session.getAttribute(LoginCon.SESSION_USER_ID) instanceof Long id ? id : null;
    }

    @GetMapping("/checkout.do")
    public String checkout(@RequestParam(value = "productId", required = false) Long productId,
                           @RequestParam(value = "size", required = false) String size,
                           @RequestParam(value = "qty", defaultValue = "1") int qty,
                           HttpSession session, Model model) {
        Long userId = loginUserId(session);
        if (userId == null) {
            return "redirect:/login.do?guest=order";
        }
        try {
            model.addAttribute("checkout", orderService.checkout(productId, size, qty));
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("buyerName", session.getAttribute(LoginCon.SESSION_USER_NAME));
        model.addAttribute("tossClientKey", toss.clientKey());
        model.addAttribute("tossReady", toss.isConfigured());
        model.addAttribute("tossTestMode", toss.isTestMode());
        return "order/checkout";
    }

    /** 주문 만들기 → 결제창 호출에 필요한 값 (금액은 서버가 계산한 값) */
    @PostMapping("/create.do")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> create(@RequestParam("productId") Long productId,
                                                      @RequestParam("size") String size,
                                                      @RequestParam("qty") int qty,
                                                      @RequestParam(value = "receiverName", required = false) String receiverName,
                                                      @RequestParam(value = "receiverPhone", required = false) String receiverPhone,
                                                      @RequestParam(value = "zipCode", required = false) String zipCode,
                                                      @RequestParam(value = "address", required = false) String address,
                                                      @RequestParam(value = "addressDetail", required = false) String addressDetail,
                                                      @RequestParam(value = "deliveryMemo", required = false) String deliveryMemo,
                                                      HttpSession session) {
        Long userId = loginUserId(session);
        if (userId == null) {
            return error(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        if (!toss.isConfigured()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "결제 설정(토스페이먼츠 키)이 아직 없습니다. .env 를 확인해 주세요.");
        }
        try {
            ShopOrder order = orderService.createOrder(userId, productId, size, qty,
                    DeliveryInfo.of(receiverName, receiverPhone, zipCode, address, addressDetail, deliveryMemo));
            User user = userRepository.findById(userId).orElse(null);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("orderNo", order.getOrderNo());
            body.put("orderName", order.orderName());
            body.put("amount", order.getTotalAmount());
            body.put("customerName", user == null ? null : user.getName());
            body.put("customerEmail", user == null ? null : user.getEmail());
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @GetMapping("/complete.do")
    public String complete(@RequestParam(value = "orderNo", required = false) String orderNo,
                           HttpSession session, Model model) {
        Long userId = loginUserId(session);
        if (userId == null) {
            return "redirect:/login.do?guest=order";
        }
        ShopOrder order = orderService.findMyOrder(userId, orderNo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        model.addAttribute("order", order);
        model.addAttribute("payment", paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId()).orElse(null));
        return "order/complete";
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
