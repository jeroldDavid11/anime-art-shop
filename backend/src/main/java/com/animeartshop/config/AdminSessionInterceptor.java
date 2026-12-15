package com.animeartshop.config;

import com.animeartshop.service.AdminAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Signs out admin sessions that logged in before the password was changed.
 * Runs on /api/admin/** (except login), after Spring Security has checked the login.
 */
@Component
public class AdminSessionInterceptor implements HandlerInterceptor {
    private final AdminAuthService auth;

    public AdminSessionInterceptor(AdminAuthService auth) { this.auth = auth; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        if (!auth.isAdmin()) return true; // not logged in: Spring Security / the endpoint handles it
        HttpSession session = req.getSession(false);
        if (auth.sessionIsCurrent(session)) return true;
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        res.setStatus(401);
        res.setContentType("application/json");
        res.getWriter().write("{\"status\":401,\"message\":\"Your admin password was changed. Please log in again.\"}");
        return false;
    }
}
