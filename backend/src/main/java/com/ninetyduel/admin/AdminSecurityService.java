package com.ninetyduel.admin;

import com.ninetyduel.exception.ApiException;
import com.ninetyduel.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Admin access: allow-listed e-mail + app password (normal login) + a 6-digit authenticator code.
 * A valid code returns a separate admin token that is good for one hour and only for /api/admin.
 */
@Service
@RequiredArgsConstructor
public class AdminSecurityService {

    static final Duration SESSION = Duration.ofHours(1);
    static final int MAX_FAILURES = 5;
    static final Duration LOCK = Duration.ofMinutes(15);
    private static final String ISSUER = "ninetyduel-admin";

    private final JdbcTemplate jdbc;
    private final JwtProperties jwtProperties;

    @Value("${app.admin.emails:}")
    private String adminEmails;

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public boolean isAdmin(String email) {
        if (email == null) return false;
        Set<String> allowed = Arrays.stream(adminEmails.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT)).filter(e -> !e.isEmpty()).collect(Collectors.toSet());
        return allowed.contains(email.toLowerCase(Locale.ROOT));
    }

    public void requireAdmin(String email) {
        if (!isAdmin(email)) throw new ApiException("Not found", HttpStatus.NOT_FOUND);
    }

    public boolean isEnrolled(String email) {
        Integer n = jdbc.queryForObject("select count(*) from admin_totp where email = ? and confirmed_at is not null",
                Integer.class, key(email));
        return n != null && n > 0;
    }

    /** A new secret for an admin who has not finished setup yet. Refused once the authenticator is confirmed. */
    @Transactional
    public Map<String, String> setup(String email, HttpServletRequest request) {
        if (isEnrolled(email)) {
            throw new ApiException("İki adımlı doğrulama zaten kurulu.", HttpStatus.CONFLICT);
        }
        String secret = Totp.newSecret();
        jdbc.update("insert into admin_totp (email, secret) values (?, ?) "
                + "on conflict (email) do update set secret = excluded.secret, last_step = 0", key(email), secret);
        log(email, "SETUP", request);
        String label = URLEncoder.encode("NinetyDuel Admin:" + email, StandardCharsets.UTF_8).replace("+", "%20");
        String uri = "otpauth://totp/" + label + "?secret=" + secret + "&issuer=NinetyDuel%20Admin&digits=6&period=30";
        return Map.of("secret", secret, "uri", uri);
    }

    /**
     * Checks the code; on success confirms the setup and returns a one-hour admin token. No surrounding
     * transaction on purpose: failed attempts must stay in the access log even though the call then fails.
     */
    public Map<String, Object> startSession(String email, String code, HttpServletRequest request) {
        if (isLocked(email)) {
            log(email, "LOCKED", request);
            throw new ApiException("Çok fazla hatalı kod. 15 dakika sonra tekrar dene.", HttpStatus.TOO_MANY_REQUESTS);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select secret, last_step from admin_totp where email = ?", key(email));
        if (rows.isEmpty()) {
            throw new ApiException("Önce iki adımlı doğrulamayı kur.", HttpStatus.BAD_REQUEST);
        }
        String secret = (String) rows.get(0).get("secret");
        long lastStep = ((Number) rows.get(0).get("last_step")).longValue();
        long step = Totp.matchingStep(secret, code == null ? null : code.replace(" ", ""), Instant.now().getEpochSecond());
        // the conditional update also stops two requests from using the same code at once
        boolean ok = step > lastStep && jdbc.update("update admin_totp set last_step = ?, "
                + "confirmed_at = coalesce(confirmed_at, now()) where email = ? and last_step < ?",
                step, key(email), step) == 1;
        if (!ok) {   // wrong, or a code that was already used
            Deque<Instant> q = failures.computeIfAbsent(key(email), k -> new ArrayDeque<>());
            synchronized (q) { q.addLast(Instant.now()); }
            log(email, "BAD_CODE", request);
            throw new ApiException("Kod hatalı ya da süresi dolmuş.", HttpStatus.UNAUTHORIZED);
        }
        failures.remove(key(email));
        log(email, "LOGIN", request);
        Instant expires = Instant.now().plus(SESSION);
        String token = Jwts.builder()
                .issuer(ISSUER)
                .subject(key(email))
                .issuedAt(new Date())
                .expiration(Date.from(expires))
                .signWith(signingKey())
                .compact();
        return Map.of("adminToken", token, "expiresAt", expires.toString());
    }

    /** @return the admin e-mail of a valid admin token, else a 401. */
    public String requireAdminToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ApiException("Yönetici oturumu gerekli.", HttpStatus.UNAUTHORIZED);
        }
        try {
            Claims c = Jwts.parser().verifyWith(signingKey()).requireIssuer(ISSUER).build()
                    .parseSignedClaims(token).getPayload();
            String email = c.getSubject();
            if (!isAdmin(email)) throw new ApiException("Yönetici oturumu gerekli.", HttpStatus.UNAUTHORIZED);
            return email;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("Yönetici oturumunun süresi doldu. Tekrar giriş yap.", HttpStatus.UNAUTHORIZED);
        }
    }

    public List<Map<String, Object>> recentAccess() {
        return jdbc.queryForList("select email, event, ip, user_agent, "
                + "to_char(created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as at "
                + "from admin_access_log order by created_at desc limit 30");
    }

    private boolean isLocked(String email) {
        Deque<Instant> q = failures.get(key(email));
        if (q == null) return false;
        Instant cutoff = Instant.now().minus(LOCK);
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) q.pollFirst();
            return q.size() >= MAX_FAILURES;
        }
    }

    private void log(String email, String event, HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        if (ua != null && ua.length() > 300) ua = ua.substring(0, 300);
        jdbc.update("insert into admin_access_log (email, event, ip, user_agent) values (?, ?, ?, ?)",
                key(email), event, request.getRemoteAddr(), ua);
    }

    /** A key of its own, derived from the JWT secret, so app tokens can never pass as admin tokens. */
    private SecretKey signingKey() {
        try {
            byte[] k = MessageDigest.getInstance("SHA-256")
                    .digest(("admin-session|" + jwtProperties.getSecret()).getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(k);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String key(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
