package com.mosinsa.guest;

import com.mosinsa.controller.LoginCon;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 쇼핑 화면은 "로그인한 회원" 또는 "비로그인 이용 중"인 사람만 볼 수 있게 막음
 *   (어디에 적용하는지는 SiteWebConfig 참고: 로그인 화면, 정적 파일 등은 제외)
 *
 *   로그인함                  → 통과
 *   비로그인 이용 중 / 확인 중 → 통과
 *   확인 창에 답 없음         → 세션 종료 → 로그인 화면 (?guest=timeout)
 *   30분 지남                 → 세션 종료 → 로그인 화면 (?guest=expired)
 *   둘 다 아님                → 로그인 화면
 */
@Component
public class SiteAccessInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(SiteAccessInterceptor.class);

    public static final String LOGIN_URL = "/login.do";

    private final GuestPolicy policy;

    @Autowired
    public SiteAccessInterceptor() {
        this(GuestPolicy.SYSTEM);
    }

    SiteAccessInterceptor(GuestPolicy policy) {
        this.policy = policy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(LoginCon.SESSION_LOGIN_ID) != null) {
            return true;   // 로그인한 회원
        }

        GuestPolicy.Status status = policy.status(session);
        switch (status.state()) {
            case ACTIVE, ASKING -> {
                return true;
            }
            case NO_ANSWER -> {
                log.info("비로그인 종료: 계속 이용 확인에 답 없음");
                session.invalidate();
                response.sendRedirect(request.getContextPath() + LOGIN_URL + "?guest=timeout");
            }
            case EXPIRED -> {
                log.info("비로그인 종료: 30분 지남");
                session.invalidate();
                response.sendRedirect(request.getContextPath() + LOGIN_URL + "?guest=expired");
            }
            default -> response.sendRedirect(request.getContextPath() + LOGIN_URL);
        }
        return false;
    }
}
