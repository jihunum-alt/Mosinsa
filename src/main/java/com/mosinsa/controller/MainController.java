package com.mosinsa.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MainController {

    /** 사이트 첫 진입 → 포탈 */
    @GetMapping("/")
    public String root() {
        return "redirect:" + PortalCon.PORTAL_URL;
    }

    /** 예전 주소(/portal.do)로 들어와도 새 주소로 이동 (북마크 호환) */
    @GetMapping("/portal.do")
    public String legacyPortal() {
        return "redirect:" + PortalCon.PORTAL_URL;
    }
}
