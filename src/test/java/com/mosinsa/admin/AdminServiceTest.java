package com.mosinsa.admin;

import com.mosinsa.admin.AdminService.StockFilter;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class AdminServiceTest {

    ProductRepository productRepository = mock(ProductRepository.class);
    UserRepository userRepository = mock(UserRepository.class);
    AdminService service = new AdminService(productRepository, userRepository, mock(AdminQueryRepository.class));

    Product shirt = product("오버핏 반팔", "무신사 스탠다드", Category.SHORT_SLEEVE, 30, Product.Status.ON_SALE);
    Product low = product("린넨 셔츠", "브랜드A", Category.LONG_SLEEVE, 5, Product.Status.ON_SALE);
    Product out = product("데님 팬츠", "브랜드B", Category.JEANS, 0, Product.Status.SOLD_OUT);
    Product hidden = product("숨김 자켓", "브랜드C", Category.JACKET, 10, Product.Status.HIDDEN);
    List<Product> all = List.of(shirt, low, out, hidden);

    private static Product product(String name, String brand, Category category, int stock, Product.Status status) {
        return new Product(name, brand, category, 10000, null, stock, null, status);
    }

    @Test
    void stockSummaryCounts() {
        assertThat(service.stockSummary(all)).isEqualTo(new AdminService.StockSummary(4, 1, 1, 1));
    }

    @Test
    void filterByStock() {
        assertThat(service.filterProducts(all, null, StockFilter.LOW, null)).containsExactly(low);
        assertThat(service.filterProducts(all, null, StockFilter.OUT, null)).containsExactly(out);
        assertThat(service.filterProducts(all, null, StockFilter.ALL, null)).hasSize(4);   // 숨김도 포함
    }

    @Test
    void filterByCategoryAndKeyword() {
        assertThat(service.filterProducts(all, Category.JEANS, StockFilter.ALL, "")).containsExactly(out);
        assertThat(service.filterProducts(all, null, StockFilter.ALL, "  무신사 ")).containsExactly(shirt);  // 브랜드 검색
        assertThat(service.filterProducts(all, null, StockFilter.ALL, "셔츠")).containsExactly(low);          // 상품명 검색
    }

    @Test
    void stockFilterFromUnknownValueIsAll() {
        assertThat(StockFilter.from("low")).isEqualTo(StockFilter.LOW);
        assertThat(StockFilter.from("??")).isEqualTo(StockFilter.ALL);
        assertThat(StockFilter.from(null)).isEqualTo(StockFilter.ALL);
    }

    @Test
    void updateStock() {
        given(productRepository.findById(1L)).willReturn(Optional.of(shirt));

        assertThat(service.updateStock(1L, 0)).isEqualTo("오버핏 반팔");
        assertThat(shirt.getStockQty()).isZero();
        assertThat(shirt.isSoldOut()).isTrue();
    }

    @Test
    void updateStockRejectsBadValues() {
        given(productRepository.findById(1L)).willReturn(Optional.of(shirt));

        assertThatThrownBy(() -> service.updateStock(1L, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateStock(1L, Product.MAX_STOCK_QTY + 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateStock(2L, 5)).hasMessage("상품을 찾을 수 없습니다.");
        assertThat(shirt.getStockQty()).isEqualTo(30);   // 실패하면 그대로
    }

    @Test
    void unlockLockedUser() {
        User user = new User("user07", "hash", "잠긴회원", "u7@test.com", User.Role.USER, User.Status.ACTIVE);
        for (int i = 0; i < User.MAX_FAIL_COUNT; i++) {
            user.loginFailed();
        }
        assertThat(user.getStatus()).isEqualTo(User.Status.LOCKED);
        given(userRepository.findById(7L)).willReturn(Optional.of(user));

        assertThat(service.unlockUser(7L)).isEqualTo("user07");
        assertThat(user.getStatus()).isEqualTo(User.Status.ACTIVE);
        assertThat(user.getFailCount()).isZero();
    }

    @Test
    void unlockActiveUserFails() {
        User user = new User("user01", "hash", "김민준", "u1@test.com", User.Role.USER, User.Status.ACTIVE);
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        assertThatThrownBy(() -> service.unlockUser(1L)).hasMessage("잠긴 계정이 아닙니다.");
    }

    @Test
    void updatePriceValidatesAndSaves() {
        given(productRepository.findById(1L)).willReturn(java.util.Optional.of(shirt));
        service.updatePrice(1L, 30000, 25000L);
        assertThat(shirt.getFinalPrice()).isEqualTo(25000);
        service.updatePrice(1L, 30000, null);
        assertThat(shirt.isOnSale()).isFalse();

        assertThatThrownBy(() -> service.updatePrice(1L, 0, null)).hasMessageContaining("정가는");
        assertThatThrownBy(() -> service.updatePrice(1L, 30000, 30000L)).hasMessageContaining("정가보다 낮게");
        assertThatThrownBy(() -> service.updatePrice(1L, 30000, 0L)).hasMessageContaining("할인가는");
        assertThat(shirt.getPrice()).isEqualTo(30000);   // 잘못된 값이면 그대로
    }
}
