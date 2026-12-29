package com.mosinsa.order;

import com.mosinsa.payment.Payment;
import com.mosinsa.payment.PaymentRepository;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 주문 만들기 ("바로 구매" → 주문서 → 결제하기 직전까지)
 *
 *   금액은 항상 서버가 DB 상품 가격으로 계산함 (화면에서 보낸 금액은 쓰지 않음)
 *   배송비도 DB(DELIVERY_POLICY)에서 읽음. 관리자 화면에서 바꿀 수 있음
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    public static final int MIN_QTY = 1;
    public static final int MAX_QTY = 10;

    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String ORDER_NO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 주문서에 보여 줄 내용 */
    public record Checkout(Product product, String size, int qty, long unitPrice, long productAmount,
                           long deliveryFee, long totalAmount, String deliveryLabel) {
    }

    private final ProductRepository productRepository;
    private final ShopOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final DeliveryPolicyService deliveryPolicyService;

    public OrderService(ProductRepository productRepository, ShopOrderRepository orderRepository,
                        PaymentRepository paymentRepository, DeliveryPolicyService deliveryPolicyService) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.deliveryPolicyService = deliveryPolicyService;
    }

    /** 상품 종류별 고를 수 있는 사이즈 (상세 페이지와 같음) */
    public static List<String> sizesOf(Category category) {
        return category.getSizeType() == Category.SizeType.DRESS ? List.of("S", "M", "L") : List.of("S", "M", "L", "XL");
    }

    /**
     * 주문서 계산 (주문을 만들지는 않음)
     * @throws IllegalArgumentException 살 수 없는 상품 / 잘못된 사이즈·수량 (메시지는 화면에 보여줌)
     */
    @Transactional(readOnly = true)
    public Checkout checkout(Long productId, String size, int qty) {
        Product product = productId == null ? null : productRepository.findById(productId).orElse(null);
        if (product == null || product.getStatus() == Product.Status.HIDDEN) {
            throw new IllegalArgumentException("상품을 찾을 수 없습니다.");
        }
        if (product.isSoldOut()) {
            throw new IllegalArgumentException("품절된 상품입니다.");
        }
        if (size == null || !sizesOf(product.getCategory()).contains(size)) {
            throw new IllegalArgumentException("사이즈를 선택해 주세요.");
        }
        if (qty < MIN_QTY || qty > MAX_QTY) {
            throw new IllegalArgumentException("수량은 " + MIN_QTY + "~" + MAX_QTY + "개까지 주문할 수 있습니다.");
        }
        if (product.getStockQty() < qty) {
            throw new IllegalArgumentException("재고가 부족합니다. (남은 수량 " + product.getStockQty() + "개)");
        }
        long unitPrice = product.getFinalPrice();
        long productAmount = unitPrice * qty;
        DeliveryPolicy policy = deliveryPolicyService.current();
        long deliveryFee = policy.feeFor(productAmount);
        return new Checkout(product, size, qty, unitPrice, productAmount, deliveryFee, productAmount + deliveryFee,
                policy.getLabel());
    }

    /**
     * 주문 만들기: ORDERS(결제 대기) + ORDER_ITEMS + PAYMENTS(READY)
     *   이 주문번호와 금액을 서버에 먼저 저장해 두고, 결제 승인 때 비교함 (금액 조작 방지)
     */
    @Transactional   // userId 가 null 이면 비회원 주문
    public ShopOrder createOrder(Long userId, Long productId, String size, int qty, DeliveryInfo delivery) {
        delivery.validate();
        Checkout c = checkout(productId, size, qty);

        ShopOrder order = new ShopOrder(newOrderNo(), userId, c.productAmount(), c.deliveryFee(), delivery);
        order.addItem(new OrderItem(c.product().getId(), c.product().getName(), size, c.unitPrice(), qty));
        orderRepository.save(order);
        paymentRepository.save(Payment.ready(order.getId(), order.getTotalAmount()));

        log.info("주문 생성 | {} | userId={} | {}원", order.getOrderNo(), userId, order.getTotalAmount());
        return order;
    }

    /** 내 주문만 조회 (다른 사람 주문번호를 넣어도 못 봄) */
    @Transactional(readOnly = true)
    public Optional<ShopOrder> findMyOrder(OrderOwner owner, String orderNo) {
        if (orderNo == null) {
            return Optional.empty();
        }
        return orderRepository.findByOrderNo(orderNo).filter(owner::owns);
    }

    /** 예: MS20261214153012-K7QX2P (토스 주문번호 규칙: 영문·숫자·-·_ 6~64자) */
    static String newOrderNo() {
        StringBuilder sb = new StringBuilder("MS")
                .append(LocalDateTime.now(ZoneId.of("Asia/Seoul")).format(ORDER_NO_TIME)).append('-');
        for (int i = 0; i < 6; i++) {
            sb.append(ORDER_NO_CHARS.charAt(RANDOM.nextInt(ORDER_NO_CHARS.length())));
        }
        return sb.toString();
    }
}
