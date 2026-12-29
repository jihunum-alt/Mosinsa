package com.mosinsa.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;

/**
 * 상품 (PRODUCTS 테이블)
 */
@Entity
@DynamicUpdate   // 바뀐 컬럼만 UPDATE → 가격을 고치는 사이 주문으로 줄어든 재고를 덮어쓰지 않음
@Table(name = "PRODUCTS")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "PRODUCT_ID")
    private Long id;

    @Column(name = "NAME", nullable = false, length = 200)
    private String name;

    @Column(name = "BRAND", length = 100)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(name = "CATEGORY", nullable = false, length = 50)
    private Category category;

    /** 상품 설명 (CLOB, 줄바꿈 포함 텍스트) - 상세 페이지에서 사용 */
    @Lob
    @Column(name = "DESCRIPTION")
    private String description;

    @Column(name = "PRICE", nullable = false)
    private long price;

    @Column(name = "SALE_PRICE")
    private Long salePrice;

    @Column(name = "STOCK_QTY", nullable = false)
    private int stockQty;

    @Column(name = "THUMBNAIL_URL", length = 500)
    private String thumbnailUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "CREATED_AT", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "UPDATED_AT", insertable = false)
    private LocalDateTime updatedAt;

    /** 관리자 화면에서 입력할 수 있는 재고 최대값 */
    public static final int MAX_STOCK_QTY = 999_999;

    /** 관리자 화면에서 입력할 수 있는 가격 최대값 (원) */
    public static final long MAX_PRICE = 99_999_999;

    protected Product() {
    }

    /** 테스트 등에서 상품 객체를 만들 때 사용 */
    public Product(String name, String brand, Category category, long price, Long salePrice,
                   int stockQty, String thumbnailUrl, Status status) {
        this.name = name;
        this.brand = brand;
        this.category = category;
        this.price = price;
        this.salePrice = salePrice;
        this.stockQty = stockQty;
        this.thumbnailUrl = thumbnailUrl;
        this.status = status;
    }

    /** 테스트에서 설명을 넣을 때 사용 */
    public Product withDescription(String description) {
        this.description = description;
        return this;
    }

    // ===== 관리자 기능 =====

    /** 재고 수량 변경 (트랜잭션 안에서 호출하면 JPA 가 자동으로 UPDATE) */
    public void changeStock(int stockQty) {
        if (stockQty < 0 || stockQty > MAX_STOCK_QTY) {
            throw new IllegalArgumentException("재고는 0 ~ " + MAX_STOCK_QTY + " 사이로 입력하세요.");
        }
        this.stockQty = stockQty;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 가격 변경
     * @param salePrice 할인가 (null 이면 할인 안 함)
     */
    public void changePrice(long price, Long salePrice) {
        if (price < 1 || price > MAX_PRICE) {
            throw new IllegalArgumentException("정가는 1 ~ " + MAX_PRICE + "원 사이로 입력하세요.");
        }
        if (salePrice != null && (salePrice < 1 || salePrice >= price)) {
            throw new IllegalArgumentException("할인가는 1원 이상, 정가보다 낮게 입력하세요. (할인하지 않으면 비워 두세요)");
        }
        this.price = price;
        this.salePrice = salePrice;
        this.updatedAt = LocalDateTime.now();
    }

    // ===== 화면 표시용 계산 =====

    /** 할인 중인지 (할인가가 있고 정가보다 낮을 때) */
    public boolean isOnSale() {
        return salePrice != null && salePrice < price;
    }

    /** 실제 판매가 */
    public long getFinalPrice() {
        return isOnSale() ? salePrice : price;
    }

    /** 할인율(%) - 할인 중이 아니면 0 */
    public int getDiscountRate() {
        if (!isOnSale() || price == 0) {
            return 0;
        }
        return (int) ((price - salePrice) * 100 / price);
    }

    /** 품절 여부 (상태가 SOLD_OUT 이거나 재고 0) */
    public boolean isSoldOut() {
        return status == Status.SOLD_OUT || stockQty <= 0;
    }

    // ===== getter =====

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getBrand() { return brand; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public long getPrice() { return price; }
    public Long getSalePrice() { return salePrice; }
    public int getStockQty() { return stockQty; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public Status getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public enum Status { ON_SALE, SOLD_OUT, HIDDEN }
}
