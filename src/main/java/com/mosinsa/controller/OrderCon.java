package com.mosinsa.controller;

import com.mosinsa.address.AddressService;
import com.mosinsa.guest.GuestPolicy;
import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.order.OrderOwner;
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

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 주문 (회원, 비회원 모두 가능)
 *   비회원 주문은 USER_ID 없이 저장하고, 주문번호를 세션에 기억해 둠 → 그 브라우저에서만 볼 수 있음
 *
 *   GET  /order/checkout.do?productId=&size=&qty=  : 주문서 (상세 페이지 "바로 구매")
 *   POST /order/create.do                          : 주문 만들기 → 결제창에 넘길 값 (JSON)
 *   GET  /order/complete.do?orderNo=               : 주문 완료 화면
 */
@Controller
@RequestMapping("/order")
public class OrderCon {

    /** 세션 키: 이 브라우저에서 비회원으로 만든 주문번호들 (Set) */
    static final String SESSION_GUEST_ORDERS = "guestOrderNos";

    private final OrderService orderService;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final AddressService addressService;
    private final TossProperties toss;

    public OrderCon(OrderService orderService, PaymentRepository paymentRepository,
                    UserRepository userRepository, AddressService addressService, TossProperties toss) {
        this.orderService = orderService;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.addressService = addressService;
        this.toss = toss;
    }

    /** 로그인한 회원 번호 (비로그인이면 null) */
    static Long loginUserId(HttpSession session) {
        return session != null && session.getAttribute(LoginCon.SESSION_USER_ID) instanceof Long id ? id : null;
    }

    /** 지금 접속한 사람 (회원 번호 + 비회원으로 만든 주문번호들) */
    @SuppressWarnings("unchecked")
    static OrderOwner owner(HttpSession session) {
        Set<String> orderNos = session.getAttribute(SESSION_GUEST_ORDERS) instanceof Set<?> s ? (Set<String>) s : Set.of();
        return new OrderOwner(loginUserId(session), orderNos);
    }

    /** 비회원 주문번호를 세션에 기억 (새 Set 을 만들어 바꿔 넣음 → 동시에 읽어도 안전) */
    private static void rememberGuestOrder(HttpSession session, String orderNo) {
        Set<String> orderNos = new HashSet<>(owner(session).guestOrderNos());
        orderNos.add(orderNo);
        session.setAttribute(SESSION_GUEST_ORDERS, orderNos);
    }

    @GetMapping("/checkout.do")
    public String checkout(@RequestParam(value = "productId", required = false) Long productId,
                           @RequestParam(value = "size", required = false) String size,
                           @RequestParam(value = "qty", defaultValue = "1") int qty,
                           HttpSession session, Model model) {
        Long userId = loginUserId(session);
        try {
            model.addAttribute("checkout", orderService.checkout(productId, size, qty));
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("buyerName", session.getAttribute(LoginCon.SESSION_USER_NAME));
        if (userId != null) {
            model.addAttribute("addresses", addressService.list(userId));   // 저장해 둔 배송지 (최대 3개)
        }
        model.addAttribute("tossClientKey", toss.clientKey());
        model.addAttribute("tossReady", toss.isConfigured());
        model.addAttribute("tossProblem", toss.problem());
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
        if (!toss.isConfigured()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, toss.problem());
        }
        try {
            ShopOrder order = orderService.createOrder(userId, productId, size, qty,
                    DeliveryInfo.of(receiverName, receiverPhone, zipCode, address, addressDetail, deliveryMemo));
            User user = userId == null ? null : userRepository.findById(userId).orElse(null);
            if (userId == null) {
                rememberGuestOrder(session, order.getOrderNo());
                GuestPolicy.SYSTEM.keepUsing(session);   // 결제 도중에 "계속 이용하시겠습니까?"가 뜨지 않게
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("orderNo", order.getOrderNo());
            body.put("orderName", order.orderName());
            body.put("amount", order.getTotalAmount());
            body.put("customerName", user == null ? order.getReceiverName() : user.getName());
            body.put("customerEmail", user == null ? null : user.getEmail());
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @GetMapping("/complete.do")
    public String complete(@RequestParam(value = "orderNo", required = false) String orderNo,
                           HttpSession session, Model model) {
        OrderOwner owner = owner(session);
        if (owner.isNobody()) {
            return "redirect:/login.do?guest=payment";
        }
        ShopOrder order = orderService.findMyOrder(owner, orderNo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        model.addAttribute("order", order);
        model.addAttribute("payment", paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId()).orElse(null));
        return "order/complete";
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
