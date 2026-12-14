package com.mosinsa.controller;

import com.mosinsa.chat.ChatHours;
import com.mosinsa.chat.ChatServerSettings;
import com.mosinsa.guest.GuestPolicy;
import com.mosinsa.product.Category;
import com.mosinsa.user.User;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 모든 화면에서 공통으로 쓰는 값을 Model 에 넣어줌
 *   - categories : 햄버거 메뉴의 카테고리 목록 (fragments/header.html 에서 사용)
 *   - loginName  : 로그인한 회원 이름 (로그인 안 했으면 null)
 *   - isAdmin    : 관리자로 로그인했는지 (헤더의 "관리자 페이지" 버튼 표시용)
 *   - chatHoursLabel : 실시간 상담 운영 시간 문구 (fragments/chat.html)
 *   - chatSocketUrl / chatTokenUrl : 파이썬 채팅 서버 주소와 토큰 주소 (java 설정이면 둘 다 null)
 *   - guest      : 비로그인 이용 상태 (비로그인이 아니면 null) → 헤더의 남은 시간, 확인 창(guest.js)
 */
@ControllerAdvice
public class GlobalModelAdvice {

    /** 화면만 띄우는 테스트(@WebMvcTest)에는 ChatHours 빈이 없을 수 있어서 ObjectProvider 로 받음 */
    private final ObjectProvider<ChatHours> chatHours;
    private final ObjectProvider<ChatServerSettings> chatServer;

    public GlobalModelAdvice(ObjectProvider<ChatHours> chatHours, ObjectProvider<ChatServerSettings> chatServer) {
        this.chatHours = chatHours;
        this.chatServer = chatServer;
    }

    @ModelAttribute("chatSocketUrl")
    public String chatSocketUrl() {
        ChatServerSettings settings = chatServer.getIfAvailable();
        return settings == null ? null : settings.socketUrl();
    }

    @ModelAttribute("chatTokenUrl")
    public String chatTokenUrl() {
        ChatServerSettings settings = chatServer.getIfAvailable();
        return settings == null ? null : settings.tokenUrl();
    }

    @ModelAttribute("categories")
    public Category[] categories() {
        return Category.values();
    }

    @ModelAttribute("chatHoursLabel")
    public String chatHoursLabel() {
        ChatHours hours = chatHours.getIfAvailable();
        return hours == null ? ChatHours.DEFAULT_LABEL : hours.label();
    }

    @ModelAttribute("loginName")
    public String loginName(HttpServletRequest request) {
        HttpSession session = request.getSession(false);   // 세션이 없으면 새로 만들지 않음
        return session == null ? null : (String) session.getAttribute(LoginCon.SESSION_USER_NAME);
    }

    @ModelAttribute("guest")
    public GuestPolicy.Status guest(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(LoginCon.SESSION_LOGIN_ID) != null) {
            return null;   // 로그인한 회원은 비로그인이 아님
        }
        GuestPolicy.Status status = GuestPolicy.SYSTEM.status(session);
        return status.canUse() ? status : null;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(HttpServletRequest request) {
        return isAdminSession(request.getSession(false));
    }

    /** 세션의 권한이 ADMIN 인지 (AdminInterceptor 에서도 같이 사용) */
    public static boolean isAdminSession(HttpSession session) {
        return session != null && User.Role.ADMIN.name().equals(session.getAttribute(LoginCon.SESSION_ROLE));
    }
}
