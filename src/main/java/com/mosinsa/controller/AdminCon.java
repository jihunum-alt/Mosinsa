package com.mosinsa.controller;

import com.mosinsa.admin.AdminService;
import com.mosinsa.admin.AdminService.StockFilter;
import com.mosinsa.payment.Payment;
import com.mosinsa.payment.PaymentService;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Set;

/**
 * 관리자 페이지 컨트롤러
 *   관리자 권한 검사는 AdminInterceptor 가 먼저 하므로 여기서는 하지 않음
 *
 *   GET  /admin/product.do          : 상품 재고
 *   POST /admin/product/stock.do    : 재고 수정
 *   GET  /admin/payment.do          : 결제 내역
 *   POST /admin/payment/cancel.do   : 결제 취소 (토스페이먼츠 전체/부분 취소)
 *   GET  /admin/login-history.do    : 유저 접속 (로그인 이력)
 *   POST /admin/user/unlock.do      : 잠긴 계정 해제
 *   GET  /admin/inquiry.do          : 문의글 목록
 *   GET  /admin/inquiry/detail.do   : 문의글 상세
 *   GET  /admin/chat.do             : 실시간 상담 (웹소켓으로 고객과 대화, chat 패키지 참고)
 */
@Controller
@RequestMapping("/admin")
public class AdminCon {

    private static final Set<String> PAYMENT_STATUSES = Set.of("READY", "PAID", "FAILED", "PARTIAL_CANCELED", "CANCELED");
    private static final Set<String> INQUIRY_STATUSES = Set.of("WAITING", "ANSWERED");

    private final AdminService adminService;
    private final PaymentService paymentService;

    public AdminCon(AdminService adminService, PaymentService paymentService) {
        this.adminService = adminService;
        this.paymentService = paymentService;
    }

    /** /admin 으로 들어오면 첫 메뉴(상품 재고)로 */
    @GetMapping({"", "/", "/index.do"})
    public String index() {
        return "redirect:/admin/product.do";
    }

    // ===== 상품 재고 =====

    @GetMapping("/product.do")
    public String products(@RequestParam(value = "category", required = false) String categoryCode,
                           @RequestParam(value = "stock", required = false) String stockValue,
                           @RequestParam(value = "q", required = false) String keyword,
                           Model model) {
        Category category = Category.from(categoryCode).orElse(null);
        StockFilter stock = StockFilter.from(stockValue);

        List<Product> all = adminService.findAllProducts();
        model.addAttribute("summary", adminService.stockSummary(all));
        model.addAttribute("products", adminService.filterProducts(all, category, stock, keyword));
        model.addAttribute("selectedCategory", category);
        model.addAttribute("stock", stock.name());
        model.addAttribute("q", keyword == null ? "" : keyword.trim());
        model.addAttribute("lowStockLimit", AdminService.LOW_STOCK_LIMIT);
        model.addAttribute("maxStockQty", Product.MAX_STOCK_QTY);
        model.addAttribute("menu", "product");
        return "admin/product";
    }

    @PostMapping("/product/stock.do")
    public String updateStock(@RequestParam("id") long productId,
                              @RequestParam(value = "stockQty", required = false) Integer stockQty,
                              @RequestParam(value = "category", required = false) String category,
                              @RequestParam(value = "stock", required = false) String stock,
                              @RequestParam(value = "q", required = false) String q,
                              RedirectAttributes redirect) {
        try {
            if (stockQty == null) {
                throw new IllegalArgumentException("재고 수량을 입력하세요.");
            }
            String name = adminService.updateStock(productId, stockQty);
            redirect.addFlashAttribute("message", "'" + name + "' 재고를 " + stockQty + "개로 수정했습니다.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        // 보고 있던 필터 그대로 목록으로 돌아감
        redirect.addAttribute("category", category);
        redirect.addAttribute("stock", stock);
        redirect.addAttribute("q", q);
        return "redirect:/admin/product.do";
    }

    // ===== 결제 =====

    @GetMapping("/payment.do")
    public String payments(@RequestParam(value = "status", required = false) String status, Model model) {
        // Set.of 로 만든 Set 은 contains(null) 을 하면 오류가 나서 null 을 먼저 거름
        String selected = status != null && PAYMENT_STATUSES.contains(status) ? status : null;
        model.addAttribute("summary", adminService.paymentSummary());
        // 취소 폼마다 넣을 요청 번호 (같은 화면에서 두 번 눌러도 토스에 한 번만 취소되게)
        model.addAttribute("cancelRequestId", java.util.UUID.randomUUID().toString());
        model.addAttribute("payments", adminService.findPayments(selected));
        model.addAttribute("status", selected);
        model.addAttribute("menu", "payment");
        return "admin/payment";
    }

    /** 결제 취소: 금액을 비우면 남은 금액 전부 */
    @PostMapping("/payment/cancel.do")
    public String cancelPayment(@RequestParam("paymentId") long paymentId,
                                @RequestParam(value = "amount", required = false) Long amount,
                                @RequestParam(value = "reason", required = false) String reason,
                                @RequestParam(value = "requestId", required = false) String requestId,
                                RedirectAttributes redirect) {
        try {
            Payment.Status status = paymentService.cancel(paymentId, amount, reason, requestId);
            redirect.addFlashAttribute("message", "결제 #" + paymentId + " 취소 완료 ("
                    + (status == Payment.Status.CANCELED ? "전체 취소" : "부분 취소") + ")");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/payment.do";
    }

    // ===== 유저 접속 =====

    @GetMapping("/login-history.do")
    public String loginHistory(@RequestParam(value = "q", required = false) String keyword,
                               @RequestParam(value = "result", required = false) String result,
                               Model model) {
        String q = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Boolean success = "success".equals(result) ? Boolean.TRUE : "fail".equals(result) ? Boolean.FALSE : null;

        model.addAttribute("summary", adminService.loginSummary());
        model.addAttribute("lockedUsers", adminService.findLockedUsers());
        model.addAttribute("histories", adminService.findLoginHistory(q, success));
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("result", success == null ? "all" : (success ? "success" : "fail"));
        model.addAttribute("menu", "login");
        return "admin/login-history";
    }

    @PostMapping("/user/unlock.do")
    public String unlockUser(@RequestParam("userId") long userId, RedirectAttributes redirect) {
        try {
            String loginId = adminService.unlockUser(userId);
            redirect.addFlashAttribute("message", "'" + loginId + "' 계정의 잠금을 해제했습니다.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/login-history.do";
    }

    // ===== 실시간 상담 =====

    /** 화면만 보여 주고, 대화는 브라우저가 /ws/chat 웹소켓으로 직접 주고받음 */
    @GetMapping("/chat.do")
    public String chat(Model model) {
        model.addAttribute("menu", "chat");
        return "admin/chat";
    }

    // ===== 문의 =====

    @GetMapping("/inquiry.do")
    public String inquiries(@RequestParam(value = "status", required = false) String status, Model model) {
        String selected = status != null && INQUIRY_STATUSES.contains(status) ? status : null;
        model.addAttribute("summary", adminService.inquirySummary());
        model.addAttribute("inquiries", adminService.findInquiries(selected));
        model.addAttribute("status", selected);
        model.addAttribute("menu", "inquiry");
        return "admin/inquiry";
    }

    @GetMapping("/inquiry/detail.do")
    public String inquiryDetail(@RequestParam(value = "id", required = false) Long id, Model model) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "문의글을 찾을 수 없습니다.");
        }
        model.addAttribute("inquiry", adminService.findInquiry(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "문의글을 찾을 수 없습니다.")));
        model.addAttribute("menu", "inquiry");
        return "admin/inquiry-detail";
    }
}
