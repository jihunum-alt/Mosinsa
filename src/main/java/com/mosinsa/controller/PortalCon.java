package com.mosinsa.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 포탈 담당 컨트롤러
 *
 *   GET /portal/portal.do : 포탈 메인 화면
 *
 * 클래스에 붙은 @RequestMapping("/portal") 이 모든 메서드 주소 앞에 붙음
 *   예) @GetMapping("/portal.do") → /portal/portal.do
 */
@Controller
@RequestMapping("/portal")
public class PortalCon {

    /** 포탈 화면 주소 (다른 컨트롤러에서 redirect 할 때 사용) */
    public static final String PORTAL_URL = "/portal/portal.do";

    /** 포탈 메인 화면 → templates/portal/portal.html */
    @GetMapping({"", "/", "/portal.do"})
    public String portal() {
        return "portal/portal";
    }
}
