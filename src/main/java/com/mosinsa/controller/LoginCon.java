package com.mosinsa.controller;

import com.mosinsa.guest.GuestPolicy;
import com.mosinsa.user.LoginResult;
import com.mosinsa.user.LoginService;
import com.mosinsa.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * 로그인 / 로그아웃 담당 컨트롤러
 *
 *   GET  /login.do   : 로그인 화면 (?guest=ended|timeout|expired 면 비로그인 종료 안내)
 *   POST /login.do   : 로그인 처리 (AJAX, JSON 응답)
 *   GET  /logout.do  : 로그아웃 → 포탈로 이동
 */
@Controller
public class LoginCon {

    private static final Logger log = LoggerFactory.getLogger(LoginCon.class);

    /** 세션 키 */
    public static final String SESSION_LOGIN_ID = "loginId";
    public static final String SESSION_USER_ID = "userId";
    public static final String SESSION_USER_NAME = "userName";
    public static final String SESSION_ROLE = "role";

    private final LoginService loginService;

    public LoginCon(LoginService loginService) {
        this.loginService = loginService;
    }

    /** 로그인 화면 */
    @GetMapping({"/login", "/login.do"})
    public String loginPage(@RequestParam(value = "guest", required = false) String guest,
                            HttpSession session, Model model) {
        // 이미 로그인한 사용자는 포탈로 보냄
        if (session.getAttribute(SESSION_LOGIN_ID) != null) {
            return "redirect:" + PortalCon.PORTAL_URL;
        }
        // 비로그인 이용이 끝나서 온 경우 안내 문구 (GuestCon, SiteAccessInterceptor 가 ?guest= 를 붙여 보냄)
        model.addAttribute("guestNotice", guestNotice(guest));
        return "login";
    }

    private static String guestNotice(String code) {
        if (code == null) {
            return null;
        }
        return switch (code) {
            case "ended" -> "비로그인 이용을 종료했어요. 로그인하거나 다시 비로그인으로 둘러보세요.";
            case "timeout" -> "계속 이용 여부에 답이 없어 비로그인 이용을 종료했어요.";
            case "expired" -> "비로그인 이용 시간(최대 30분)이 끝났어요. 로그인하면 계속 쇼핑할 수 있어요.";
            case "member" -> "내정보는 로그인 후에 볼 수 있어요.";
            case "payment" -> "이용 시간이 끝나 주문을 확인할 수 없어요. 주문 완료 화면을 못 보셨다면 결제되지 않은 것이니 다시 주문해 주세요.";
            default -> null;
        };
    }

    /** 로그인 처리 (login.js 에서 AJAX 로 호출) */
    @PostMapping("/login.do")
    @ResponseBody
    public Map<String, Object> login(@RequestParam(value = "username", defaultValue = "") String username,
                                     @RequestParam(value = "password", defaultValue = "") String password,
                                     @RequestHeader(value = "User-Agent", required = false) String userAgent,
                                     HttpServletRequest request) {
        String loginId = username.trim();
        if (loginId.isEmpty() || password.isEmpty()) {
            return Map.of("success", false, "message", "아이디와 비밀번호를 입력하세요.");
        }

        LoginResult result = loginService.login(loginId, password, request.getRemoteAddr(), userAgent);
        if (!result.isSuccess()) {
            return Map.of("success", false, "message", result.message());
        }

        // 로그인 전 세션 ID 를 그대로 쓰지 않도록 새로 발급 (세션 고정 공격 방지)
        HttpSession session = request.getSession();
        request.changeSessionId();

        User user = result.user();
        GuestPolicy.clear(session);   // 비로그인으로 둘러보다 로그인한 경우 비로그인 정보는 지움
        session.setAttribute(SESSION_USER_ID, user.getId());
        session.setAttribute(SESSION_LOGIN_ID, user.getLoginId());
        session.setAttribute(SESSION_USER_NAME, user.getName());
        session.setAttribute(SESSION_ROLE, user.getRole().name());

        log.info("세션 생성: {} ({})", user.getLoginId(), user.getRole());
        return Map.of("success", true, "redirect", PortalCon.PORTAL_URL);
    }

    /** 로그아웃 */
    @GetMapping({"/logout", "/logout.do"})
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:" + PortalCon.PORTAL_URL;
    }
}
