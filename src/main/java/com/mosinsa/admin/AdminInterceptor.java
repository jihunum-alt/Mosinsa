package com.mosinsa.admin;

import com.mosinsa.controller.LoginCon;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

/**
 * /admin/** 주소는 관리자만 들어갈 수 있게 막음
 *
 * 세션에 저장된 권한만 믿지 않고 "매 요청마다 DB 에서 다시 확인"함
 *   → 관리자 권한을 뺏거나 계정을 잠그면, 이미 로그인해 있던 사람도 다음 요청부터 바로 차단됨
 *
 *   - 로그인 안 함                         → 로그인 화면으로 이동
 *   - DB 에 없는 회원 / 잠김 / 탈퇴         → 세션을 끊고 로그인 화면으로 이동
 *   - 일반 회원(USER)                       → 403 (권한 없음)
 *   - 관리자(ADMIN) + 정상(ACTIVE)          → 통과
 *
 * 막힌 시도는 SECURITY 로그(logs/security.log)에 누가/언제/어디서/어떤 주소인지 남김
 * 등록은 AdminWebConfig 에서 함
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

    /** 보안 기록 전용 로거 (logback-spring.xml 에서 logs/security.log 파일로 따로 저장) */
    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    /**
     * UserRepository 를 바로 받지 않고 ObjectProvider(필요할 때 꺼내 쓰는 상자)로 받음
     *   컨트롤러만 띄우는 테스트(@WebMvcTest)에는 DB 관련 빈이 없어서,
     *   바로 받으면 관리자와 상관없는 테스트까지 전부 시작하지 못하기 때문
     */
    private final ObjectProvider<UserRepository> userRepository;

    public AdminInterceptor(ObjectProvider<UserRepository> userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession session = request.getSession(false);
        Object sessionUserId = session == null ? null : session.getAttribute(LoginCon.SESSION_USER_ID);

        // 1. 로그인 안 함
        if (!(sessionUserId instanceof Long userId)) {
            securityLog.info("[관리자 접근 차단] 로그인 안 함 | ip={} | {} {}",
                    request.getRemoteAddr(), request.getMethod(), clean(request.getRequestURI()));
            response.sendRedirect(request.getContextPath() + "/login.do");
            return false;
        }

        // 2. DB 에서 지금 상태를 다시 확인
        Optional<User> found = userRepository.getObject().findById(userId);
        if (found.isEmpty() || !found.get().isActive()) {
            String status = found.map(u -> u.getStatus().name()).orElse("DELETED");
            securityLog.warn("[관리자 접근 차단] 사용할 수 없는 계정 → 세션 종료 | loginId={} | userId={} | status={} | ip={} | {} {}",
                    clean(session.getAttribute(LoginCon.SESSION_LOGIN_ID)), userId, status,
                    request.getRemoteAddr(), request.getMethod(), clean(request.getRequestURI()));
            session.invalidate();
            response.sendRedirect(request.getContextPath() + "/login.do");
            return false;
        }

        // 세션의 권한을 DB 값으로 맞춤 (헤더의 "관리자 페이지" 버튼도 이 값을 보고 표시됨)
        User user = found.get();
        session.setAttribute(LoginCon.SESSION_ROLE, user.getRole().name());

        // 3. 관리자가 아님
        if (user.getRole() != User.Role.ADMIN) {
            securityLog.warn("[관리자 접근 차단] 권한 없음 | loginId={} | userId={} | role={} | ip={} | {} {} | ua={}",
                    clean(user.getLoginId()), userId, user.getRole(),
                    request.getRemoteAddr(), request.getMethod(), clean(request.getRequestURI()),
                    clean(request.getHeader("User-Agent")));
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "관리자만 접근할 수 있습니다.");
            return false;
        }
        return true;
    }

    /**
     * 로그에 넣기 전에 줄바꿈 제거 + 길이 제한
     *   주소나 User-Agent 에 줄바꿈을 넣어 가짜 로그 줄을 만드는 공격(로그 위조)을 막음
     */
    static String clean(Object value) {
        if (value == null) {
            return "-";
        }
        String s = value.toString().replaceAll("[\\r\\n\\t]", "_");
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
