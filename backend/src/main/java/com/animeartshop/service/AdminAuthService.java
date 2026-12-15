package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.config.RateLimiter;
import com.animeartshop.dto.AdminDtos.AccountInfo;
import com.animeartshop.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Admin login.
 *  - Until you change it in Admin > Settings, the password is ADMIN_PASSWORD from .env.
 *  - After a change, the password is stored in the database as a BCrypt hash (never readable),
 *    and every other device that was logged in is signed out.
 *  - Forgot it? Set a new ADMIN_PASSWORD and RESET_ADMIN_PASSWORD=true in .env and restart.
 *  - 5 wrong tries locks that IP for 15 minutes.
 */
@Service
public class AdminAuthService {
    private static final Logger log = LoggerFactory.getLogger(AdminAuthService.class);
    public static final String SESSION_VERSION_ATTR = "adminSessionVersion";
    public static final int MIN_NEW_PASSWORD = 12;

    private final AppProperties props;
    private final SecurityContextRepository contextRepository;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final RateLimiter limiter = new RateLimiter(5, Duration.ofMinutes(15));
    /** Cached copy of admin_account.session_version (one shop = one server, so memory is enough). */
    private final AtomicInteger sessionVersion = new AtomicInteger(1);

    public AdminAuthService(AppProperties props, SecurityContextRepository contextRepository, JdbcTemplate jdbc,
                            PasswordEncoder encoder) {
        this.props = props;
        this.contextRepository = contextRepository;
        this.jdbc = jdbc;
        this.encoder = encoder;
        if (props.adminPassword() == null || props.adminPassword().length() < 8) {
            throw new IllegalStateException("Set ADMIN_PASSWORD (8+ characters) first.");
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (props.resetAdminPassword()) {
            jdbc.update("UPDATE admin_account SET password_hash = NULL, password_changed_at = now(), " +
                        "session_version = session_version + 1 WHERE id = 1");
            log.warn("RESET_ADMIN_PASSWORD=true: admin password reset to ADMIN_PASSWORD from .env. " +
                     "Set RESET_ADMIN_PASSWORD=false again, then change the password in Admin > Settings.");
        }
        Integer v = jdbc.queryForObject("SELECT session_version FROM admin_account WHERE id = 1", Integer.class);
        sessionVersion.set(v == null ? 1 : v);
    }

    // ---------------- login / logout ----------------

    public void login(String password, HttpServletRequest req, HttpServletResponse res) {
        String ip = req.getRemoteAddr();
        if (!limiter.tryAcquire(ip)) throw ApiException.tooMany("Too many tries. Wait 15 minutes.");
        if (!passwordMatches(password)) throw ApiException.unauthorized("Wrong password.");
        limiter.reset(ip);
        startSession(req, res);
    }

    public void logout(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();
        SecurityContextHolder.clearContext();
    }

    public boolean isAdmin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    /** False when the password was changed (or reset) after this session logged in. */
    public boolean sessionIsCurrent(HttpSession session) {
        if (session == null) return false;
        Object v = session.getAttribute(SESSION_VERSION_ATTR);
        return v instanceof Integer i && i == sessionVersion.get();
    }

    // ---------------- change password ----------------

    public AccountInfo account() {
        Map<String, Object> row = jdbc.queryForMap("SELECT password_hash, password_changed_at FROM admin_account WHERE id = 1");
        Timestamp changed = (Timestamp) row.get("password_changed_at");
        return new AccountInfo(row.get("password_hash") == null ? "env" : "database",
                               changed == null ? null : changed.toInstant(), MIN_NEW_PASSWORD);
    }

    public void changePassword(String current, String next, HttpServletRequest req, HttpServletResponse res) {
        String ip = req.getRemoteAddr();
        if (!limiter.tryAcquire(ip)) throw ApiException.tooMany("Too many tries. Wait 15 minutes.");
        if (!passwordMatches(current)) throw ApiException.badRequest("Your current password is not correct.");
        if (next == null || next.length() < MIN_NEW_PASSWORD)
            throw ApiException.badRequest("The new password must be at least " + MIN_NEW_PASSWORD + " characters.");
        if (next.length() > 72) throw ApiException.badRequest("The new password is too long (max 72 characters).");
        if (next.equals(current)) throw ApiException.badRequest("The new password must be different from the current one.");
        if (next.isBlank() || next.trim().length() < MIN_NEW_PASSWORD)
            throw ApiException.badRequest("The new password can't be mostly spaces.");
        limiter.reset(ip);

        jdbc.update("UPDATE admin_account SET password_hash = ?, password_changed_at = ?, " +
                    "session_version = session_version + 1 WHERE id = 1",
                    encoder.encode(next), Timestamp.from(Instant.now()));
        Integer v = jdbc.queryForObject("SELECT session_version FROM admin_account WHERE id = 1", Integer.class);
        sessionVersion.set(v == null ? 1 : v);
        log.info("Admin password changed; other admin sessions signed out.");
        startSession(req, res); // keep THIS device logged in, with a fresh session
    }

    // ---------------- helpers ----------------

    private boolean passwordMatches(String password) {
        String given = password == null ? "" : password;
        String hash = jdbc.queryForObject("SELECT password_hash FROM admin_account WHERE id = 1", String.class);
        if (hash != null) return encoder.matches(given, hash);
        return MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8),
                                     props.adminPassword().getBytes(StandardCharsets.UTF_8));
    }

    private void startSession(HttpServletRequest req, HttpServletResponse res) {
        req.getSession(true);
        req.changeSessionId(); // new session id after login (prevents session fixation)
        req.getSession().setAttribute(SESSION_VERSION_ATTR, sessionVersion.get());
        var auth = UsernamePasswordAuthenticationToken.authenticated(
            "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(auth);
        SecurityContextHolder.setContext(ctx);
        contextRepository.saveContext(ctx, req, res);
    }
}
