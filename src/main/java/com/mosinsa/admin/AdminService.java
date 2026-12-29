package com.mosinsa.admin;

import com.mosinsa.admin.AdminRows.InquiryDetail;
import com.mosinsa.admin.AdminRows.InquiryRow;
import com.mosinsa.admin.AdminRows.InquirySummary;
import com.mosinsa.admin.AdminRows.LockedUserRow;
import com.mosinsa.admin.AdminRows.LoginHistoryRow;
import com.mosinsa.admin.AdminRows.LoginSummary;
import com.mosinsa.admin.AdminRows.PaymentRow;
import com.mosinsa.admin.AdminRows.PaymentSummary;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import com.mosinsa.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 관리자 페이지 기능
 *   - 조회 : AdminQueryRepository (SQL)
 *   - 변경 : 재고·가격 수정, 계정 잠금 해제 (JPA 엔티티 메서드)
 */
@Service
@Transactional(readOnly = true)
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    /** 재고가 이 값 이하(0 제외)면 "재고 부족" */
    public static final int LOW_STOCK_LIMIT = 5;

    /** 상품 재고 화면의 재고 필터 */
    public enum StockFilter {
        ALL, LOW, OUT;

        public static StockFilter from(String value) {
            if (value == null) return ALL;
            for (StockFilter f : values()) {
                if (f.name().equalsIgnoreCase(value.trim())) return f;
            }
            return ALL;
        }
    }

    /** 상품 재고 화면 상단 요약 */
    public record StockSummary(long total, long outOfStock, long lowStock, long hidden) {
    }

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final AdminQueryRepository queryRepository;

    public AdminService(ProductRepository productRepository, UserRepository userRepository,
                        AdminQueryRepository queryRepository) {
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.queryRepository = queryRepository;
    }

    // ===== 상품 재고 =====

    /** 숨김 상품까지 전부 (상품 번호 내림차순) */
    public List<Product> findAllProducts() {
        return productRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    /** 카테고리 / 재고 / 검색어로 거르기 (상품 수가 많지 않아서 자바에서 거름) */
    public List<Product> filterProducts(List<Product> products, Category category, StockFilter stock, String keyword) {
        String q = keyword == null ? "" : keyword.trim().toLowerCase();
        return products.stream()
                .filter(p -> category == null || p.getCategory() == category)
                .filter(p -> switch (stock) {
                    case ALL -> true;
                    case OUT -> p.getStockQty() <= 0;
                    case LOW -> p.getStockQty() > 0 && p.getStockQty() <= LOW_STOCK_LIMIT;
                })
                .filter(p -> q.isEmpty()
                        || p.getName().toLowerCase().contains(q)
                        || (p.getBrand() != null && p.getBrand().toLowerCase().contains(q)))
                .toList();
    }

    public StockSummary stockSummary(List<Product> products) {
        long out = products.stream().filter(p -> p.getStockQty() <= 0).count();
        long low = products.stream().filter(p -> p.getStockQty() > 0 && p.getStockQty() <= LOW_STOCK_LIMIT).count();
        long hidden = products.stream().filter(p -> p.getStatus() == Product.Status.HIDDEN).count();
        return new StockSummary(products.size(), out, low, hidden);
    }

    /**
     * 재고 수정
     * @return 수정된 상품 이름
     * @throws IllegalArgumentException 없는 상품이거나 재고 값이 범위를 벗어난 경우
     */
    @Transactional
    public String updateStock(long productId, int stockQty) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("상품을 찾을 수 없습니다."));
        int before = product.getStockQty();
        product.changeStock(stockQty);
        log.info("재고 수정: 상품 {} ({}) {} → {}", productId, product.getName(), before, stockQty);
        return product.getName();
    }

    /**
     * 가격 수정 (이미 한 주문은 주문 당시 가격이 따로 저장돼 있어서 바뀌지 않음)
     * @param salePrice 할인가 (null 이면 할인 안 함)
     * @return 수정된 상품 이름
     */
    @Transactional
    public String updatePrice(long productId, long price, Long salePrice) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("상품을 찾을 수 없습니다."));
        long before = product.getPrice();
        Long beforeSale = product.getSalePrice();
        product.changePrice(price, salePrice);
        log.info("가격 수정: 상품 {} ({}) 정가 {} → {} | 할인가 {} → {}",
                productId, product.getName(), before, price, beforeSale, salePrice);
        return product.getName();
    }

    // ===== 결제 =====

    public List<PaymentRow> findPayments(String status) {
        return queryRepository.findPayments(status);
    }

    public PaymentSummary paymentSummary() {
        return queryRepository.paymentSummary();
    }

    // ===== 유저 접속 =====

    public List<LoginHistoryRow> findLoginHistory(String loginId, Boolean success) {
        return queryRepository.findLoginHistory(loginId, success);
    }

    public LoginSummary loginSummary() {
        return queryRepository.loginSummary(LocalDate.now().atStartOfDay());
    }

    public List<LockedUserRow> findLockedUsers() {
        return queryRepository.findLockedUsers();
    }

    /**
     * 잠긴 계정 해제
     * @return 해제된 아이디
     * @throws IllegalArgumentException 없는 회원이거나 잠긴 계정이 아닌 경우
     */
    @Transactional
    public String unlockUser(long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다."));
        if (!user.unlock()) {
            throw new IllegalArgumentException("잠긴 계정이 아닙니다.");
        }
        log.info("계정 잠금 해제: {}", user.getLoginId());
        return user.getLoginId();
    }

    // ===== 문의 =====

    public List<InquiryRow> findInquiries(String status) {
        return queryRepository.findInquiries(status);
    }

    public Optional<InquiryDetail> findInquiry(long id) {
        return queryRepository.findInquiry(id);
    }

    public InquirySummary inquirySummary() {
        return queryRepository.inquirySummary();
    }
}
