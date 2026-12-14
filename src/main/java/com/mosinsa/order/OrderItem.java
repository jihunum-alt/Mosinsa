package com.mosinsa.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 주문 상품 (ORDER_ITEMS 테이블)
 *   상품명/가격은 주문 당시 값을 복사해서 저장 (나중에 상품 가격이 바뀌어도 주문 내역은 그대로)
 */
@Entity
@Table(name = "ORDER_ITEMS")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ORDER_ITEM_ID")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ORDER_ID", nullable = false)
    private ShopOrder order;

    @Column(name = "PRODUCT_ID", nullable = false)
    private Long productId;

    @Column(name = "PRODUCT_NAME", nullable = false, length = 200)
    private String productName;

    @Column(name = "OPTION_TEXT", length = 100)
    private String optionText;

    @Column(name = "UNIT_PRICE", nullable = false)
    private long unitPrice;

    @Column(name = "QUANTITY", nullable = false)
    private int quantity;

    @Column(name = "LINE_AMOUNT", nullable = false)
    private long lineAmount;

    protected OrderItem() {
    }

    public OrderItem(Long productId, String productName, String optionText, long unitPrice, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.optionText = optionText;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineAmount = unitPrice * quantity;   // DB 제약조건과 같은 규칙
    }

    void setOrder(ShopOrder order) {
        this.order = order;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getOptionText() { return optionText; }
    public long getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public long getLineAmount() { return lineAmount; }
}
