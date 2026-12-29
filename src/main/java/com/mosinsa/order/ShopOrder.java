package com.mosinsa.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 주문 (ORDERS 테이블)
 *   클래스 이름을 Order 로 하지 않은 이유: ORDER 는 SQL/JPQL 예약어(ORDER BY)라 헷갈리고 오류가 나기 쉬움
 */
@Entity
@Table(name = "ORDERS")
public class ShopOrder {

    public enum Status { PENDING, PAID, PREPARING, SHIPPING, DELIVERED, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ORDER_ID")
    private Long id;

    /** 화면과 토스페이먼츠에 보내는 주문번호 (영문·숫자·-·_ 6~64자, 토스 규칙) */
    @Column(name = "ORDER_NO", nullable = false, unique = true, length = 30)
    private String orderNo;

    /** 주문한 회원 번호 (비회원 주문이면 null) */
    @Column(name = "USER_ID")
    private Long userId;

    @Column(name = "PRODUCT_AMOUNT", nullable = false)
    private long productAmount;

    @Column(name = "DELIVERY_FEE", nullable = false)
    private long deliveryFee;

    @Column(name = "TOTAL_AMOUNT", nullable = false)
    private long totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "RECEIVER_NAME", nullable = false, length = 50)
    private String receiverName;

    @Column(name = "RECEIVER_PHONE", nullable = false, length = 20)
    private String receiverPhone;

    @Column(name = "ZIP_CODE", nullable = false, length = 10)
    private String zipCode;

    @Column(name = "ADDRESS", nullable = false, length = 200)
    private String address;

    @Column(name = "ADDRESS_DETAIL", length = 200)
    private String addressDetail;

    @Column(name = "DELIVERY_MEMO", length = 200)
    private String deliveryMemo;

    @Column(name = "ORDERED_AT", nullable = false)
    private LocalDateTime orderedAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected ShopOrder() {
    }

    public ShopOrder(String orderNo, Long userId, long productAmount, long deliveryFee, DeliveryInfo delivery) {
        LocalDateTime now = LocalDateTime.now();
        this.orderNo = orderNo;
        this.userId = userId;
        this.productAmount = productAmount;
        this.deliveryFee = deliveryFee;
        this.totalAmount = productAmount + deliveryFee;   // DB 제약조건과 같은 규칙
        this.status = Status.PENDING;
        this.receiverName = delivery.receiverName();
        this.receiverPhone = delivery.receiverPhone();
        this.zipCode = delivery.zipCode();
        this.address = delivery.address();
        this.addressDetail = delivery.addressDetail();
        this.deliveryMemo = delivery.deliveryMemo();
        this.orderedAt = now;
        this.updatedAt = now;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public void markPaid() {
        changeStatus(Status.PAID);
    }

    public void markCanceled() {
        changeStatus(Status.CANCELED);
    }

    private void changeStatus(Status status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    /** 결제창에 보여 줄 주문 이름 (예: "오버핏 반팔 티셔츠 외 1건") */
    public String orderName() {
        if (items.isEmpty()) {
            return orderNo;
        }
        String first = items.get(0).getProductName();
        return items.size() == 1 ? first : first + " 외 " + (items.size() - 1) + "건";
    }

    public Long getId() { return id; }
    public String getOrderNo() { return orderNo; }
    public Long getUserId() { return userId; }
    public long getProductAmount() { return productAmount; }
    public long getDeliveryFee() { return deliveryFee; }
    public long getTotalAmount() { return totalAmount; }
    public Status getStatus() { return status; }
    public String getReceiverName() { return receiverName; }
    public String getReceiverPhone() { return receiverPhone; }
    public String getZipCode() { return zipCode; }
    public String getAddress() { return address; }
    public String getAddressDetail() { return addressDetail; }
    public String getDeliveryMemo() { return deliveryMemo; }
    public LocalDateTime getOrderedAt() { return orderedAt; }
    public List<OrderItem> getItems() { return items; }
}
