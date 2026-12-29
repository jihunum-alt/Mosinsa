package com.mosinsa.controller;

import com.mosinsa.order.OrderOwner;
import com.mosinsa.payment.PaymentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 토스페이먼츠 결제창에서 돌아오는 주소
 *
 *   GET /payment/success.do?paymentKey=&orderId=&amount=  : 결제 인증 성공 → 서버에서 승인 → 완료 화면
 *   GET /payment/fail.do?code=&message=&orderId=         : 결제창에서 실패/취소
 *
 * 주의: successUrl 로 왔다고 결제가 끝난 게 아님. 여기서 금액을 확인하고 승인 API 를 불러야 결제가 확정됨
 */
@Controller
@RequestMapping("/payment")
public class PaymentCon {

    private final PaymentService paymentService;

    public PaymentCon(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/success.do")
    public String success(@RequestParam(value = "paymentKey", required = false) String paymentKey,
                          @RequestParam(value = "orderId", required = false) String orderNo,
                          @RequestParam(value = "amount", defaultValue = "-1") long amount,
                          HttpSession session, Model model) {
        OrderOwner owner = OrderCon.owner(session);
        if (owner.isNobody()) {
            return "redirect:/login.do?guest=payment";   // 승인 API 를 부르지 않았으므로 돈은 빠져나가지 않음
        }
        try {
            String done = paymentService.approve(owner, paymentKey, orderNo, amount);
            return "redirect:/order/complete.do?orderNo=" + done;
        } catch (PaymentService.PaymentFailedException e) {
            model.addAttribute("orderNo", e.getOrderNo());
            model.addAttribute("message", e.getMessage());
            return "payment/fail";
        }
    }

    @GetMapping("/fail.do")
    public String fail(@RequestParam(value = "code", required = false) String code,
                       @RequestParam(value = "message", required = false) String message,
                       @RequestParam(value = "orderId", required = false) String orderNo,
                       HttpSession session, Model model) {
        OrderOwner owner = OrderCon.owner(session);
        if (owner.isNobody()) {
            return "redirect:/login.do?guest=payment";
        }
        if (orderNo != null) {
            paymentService.fail(owner, orderNo, code, message);
        }
        model.addAttribute("orderNo", orderNo);
        model.addAttribute("code", code);
        model.addAttribute("message", "PAY_PROCESS_CANCELED".equals(code)
                ? "결제를 취소했어요." : (message == null ? "결제에 실패했어요." : message));
        return "payment/fail";
    }
}
