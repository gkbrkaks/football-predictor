package com.ninetyduel.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple per-client fixed-window limit for login/register to slow down brute force.
 * In-memory: per instance, which is enough as a first line of defence.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> PATHS = Set.of("/api/auth/login", "/api/auth/register",
            "/api/auth/password/forgot", "/api/auth/password/reset", "/api/auth/google",
            "/api/auth/google/complete");
    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_TRACKED_CLIENTS = 50_000;

    private final int maxPerWindow;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    private static final class Window {
        final long start;
        int count;

        Window(long start) {
            this.start = start;
        }
    }

    public AuthRateLimitFilter(int maxPerWindow) {
        this.maxPerWindow = Math.max(1, maxPerWindow);
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.entrySet().removeIf(e -> now - e.getValue().start >= WINDOW_MS);
        }
        String key = request.getRemoteAddr() + "|" + request.getRequestURI();
        Window window = windows.compute(key, (k, w) -> {
            Window current = (w == null || now - w.start >= WINDOW_MS) ? new Window(now) : w;
            current.count++;
            return current;
        });
        if (window.count > maxPerWindow) {
            long retryAfter = Math.max(1, (window.start + WINDOW_MS - now) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Çok fazla deneme. " + retryAfter + " saniye sonra tekrar dene.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
