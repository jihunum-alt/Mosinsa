package com.mosinsa.controller;

import com.mosinsa.order.DeliveryPolicyService;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * 상품 담당 컨트롤러
 *
 *   GET /product/list.do                         : 전체 상품 목록
 *   GET /product/list.do?category=SHORT_SLEEVE   : 카테고리별 상품 목록
 *   GET /product/detail.do?id=1                  : 상품 상세
 */
@Controller
@RequestMapping("/product")
public class ProductCon {

    private final ProductService productService;
    private final DeliveryPolicyService deliveryPolicyService;

    public ProductCon(ProductService productService, DeliveryPolicyService deliveryPolicyService) {
        this.productService = productService;
        this.deliveryPolicyService = deliveryPolicyService;
    }

    /** 상품 목록 → templates/product/list.html */
    @GetMapping("/list.do")
    public String list(@RequestParam(value = "category", required = false) String categoryCode,
                       Model model) {
        // 없는 카테고리 값이면 전체 목록을 보여줌
        Category category = Category.from(categoryCode).orElse(null);

        model.addAttribute("category", category);
        model.addAttribute("products", productService.findProducts(category));
        return "product/list";
    }

    /** 상품 상세 → templates/product/detail.html (없거나 숨김 상품이면 404) */
    @GetMapping("/detail.do")
    public String detail(@RequestParam(value = "id", required = false) Long id, Model model) {
        Product product = productService.findProduct(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));

        model.addAttribute("product", product);
        model.addAttribute("category", product.getCategory());   // 햄버거 메뉴에서 현재 카테고리 강조
        model.addAttribute("delivery", deliveryPolicyService.current());
        model.addAttribute("related", productService.findRelated(product));
        return "product/detail";
    }
}
