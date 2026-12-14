package com.mosinsa.controller;

import com.mosinsa.guest.GuestPolicy;
import com.mosinsa.guest.SiteAccessInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 비로그인(게스트) 이용
 *
 *   POST /guest/start.do   : 로그인 화면의 "비로그인" 버튼 → 비로그인 세션 시작 → 포탈로
 *   GET  /guest/status.do  : 지금 상태 (guest.js 가 확인 창을 띄우기 전에 물어봄)
 *   POST /guest/extend.do  : 확인 창에서 "예" → 10분 더
 *   POST /guest/end.do     : "아니요" / 답 없음 / 30분 끝 → 세션 종료 → 로그인 화면으로
 *
 * 규칙(30분, 10분마다 확인, 60초 안에 답)은 GuestPolicy
 */
@Controller
@RequestMapping("/guest")
public class GuestCon {

    private static final Logger log = LoggerFactory.getLogger(GuestCon.class);

    /** 종료 이유 → 로그인 화면 주소의 guest 값 */
    private static final Set<String> END_REASONS = Set.of("ended", "timeout", "expired");

    private final GuestPolicy policy;

    @Autowired
    public GuestCon() {
        this(GuestPolicy.SYSTEM);
    }

    GuestCon(GuestPolicy policy) {
        this.policy = policy;
    }

    /** 비로그인 시작 */
    @PostMapping("/start.do")
    public String start(HttpServletRequest request) {
        HttpSession old = request.getSession(false);
        if (old != null && old.getAttribute(LoginCon.SESSION_LOGIN_ID) != null) {
            return "redirect:" + PortalCon.PORTAL_URL;   // 이미 로그인한 회원은 그대로
        }
        // 예전 세션은 버리고 새 세션으로 시작 (세션 고정 공격 방지)
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = request.getSession(true);
        policy.start(session);
        log.info("비로그인 이용 시작 | ip={}", request.getRemoteAddr());
        return "redirect:" + PortalCon.PORTAL_URL;
    }

    /** 지금 상태 */
    @GetMapping("/status.do")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> status(HttpServletRequest request) {
        return reply(request.getSession(false), policy.status(request.getSession(false)));
    }

    /** "예": 10분 더 이용 */
    @PostMapping("/extend.do")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> extend(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        boolean asking = policy.status(session).state() == GuestPolicy.State.ASKING;   // 확인 창이 떠 있어야 진짜 연장
        GuestPolicy.Status status = policy.confirm(session);
        if (asking && status.canUse()) {
            log.info("비로그인 연장 | 남은 시간 {}초", status.endsInSeconds());
        }
        return reply(session, status);
    }

    /** 비로그인 끝내기 → 로그인 화면 */
    @PostMapping("/end.do")
    public String end(@RequestParam(value = "reason", defaultValue = "ended") String reason,
                      HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        // 로그인한 회원의 세션은 여기서 끊지 않음 (비로그인 세션만)
        if (GuestPolicy.isGuest(session) && session.getAttribute(LoginCon.SESSION_LOGIN_ID) == null) {
            session.invalidate();
            log.info("비로그인 종료 | 이유={}", reason);
        }
        String code = END_REASONS.contains(reason) ? reason : "ended";
        return "redirect:" + SiteAccessInterceptor.LOGIN_URL + "?guest=" + code;
    }

    /**
     * 상태를 JSON 으로
     *   계속 쓸 수 있으면 200, 아니면 401 + 로그인 화면 주소 (답 없음 / 30분 지남이면 세션도 끊음)
     */
    private static ResponseEntity<Map<String, Object>> reply(HttpSession session, GuestPolicy.Status status) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("state", status.state().name());
        body.put("promptIn", status.promptInSeconds());
        body.put("answerIn", status.answerInSeconds());
        body.put("endsIn", status.endsInSeconds());

        if (status.canUse()) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
        }
        String code = switch (status.state()) {
            case NO_ANSWER -> "timeout";
            case EXPIRED -> "expired";
            default -> null;
        };
        if (code != null && session != null) {
            session.invalidate();
        }
        body.put("redirect", SiteAccessInterceptor.LOGIN_URL + (code == null ? "" : "?guest=" + code));
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).body(body);
    }
}
