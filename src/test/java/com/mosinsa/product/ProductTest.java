package com.mosinsa.product;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductTest {

    private Product product(long price, Long salePrice, int stock, Product.Status status) {
        return new Product("상품", "브랜드", Category.PANTS, price, salePrice, stock, null, status);
    }

    @Test
    void discount() {
        Product p = product(59000, 47200L, 10, Product.Status.ON_SALE);
        assertThat(p.isOnSale()).isTrue();
        assertThat(p.getFinalPrice()).isEqualTo(47200);
        assertThat(p.getDiscountRate()).isEqualTo(20);
    }

    @Test
    void noDiscount() {
        Product p = product(59000, null, 10, Product.Status.ON_SALE);
        assertThat(p.isOnSale()).isFalse();
        assertThat(p.getFinalPrice()).isEqualTo(59000);
        assertThat(p.getDiscountRate()).isZero();
    }

    @Test
    void soldOutByStatusOrStock() {
        assertThat(product(1000, null, 5, Product.Status.SOLD_OUT).isSoldOut()).isTrue();
        assertThat(product(1000, null, 0, Product.Status.ON_SALE).isSoldOut()).isTrue();
        assertThat(product(1000, null, 5, Product.Status.ON_SALE).isSoldOut()).isFalse();
    }

    @Test
    void categoryFromCode() {
        assertThat(Category.from("field_jacket")).contains(Category.FIELD_JACKET);
        assertThat(Category.from(" JEANS ")).contains(Category.JEANS);
        assertThat(Category.from("nope")).isEmpty();
        assertThat(Category.from(null)).isEmpty();
    }
}
