package com.banksentryx.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight in-memory rate limiter (sliding 60s window per IP + route class).
 * Registered in SecurityConfig via addFilterBefore(JwtAuthFilter) so it runs before auth,
 * throttling brute-force login attempts. No external dependency (bucket4j not needed).
 *
 * Limits (per client IP):
 *   /api/v1/auth/login  ->  10 / minute
 *   other POST/PUT/PATCH/DELETE -> 60 / minute
 *   GET -> 200 / minute
 *
 * Returns HTTP 429 with a JSON body when exceeded.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    private final Map<String, Window> counters = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ip = clientIp(request);
        String routeClass = routeClass(request);
        String key = ip + "|" + routeClass;
        int limit = limitFor(routeClass);

        // Avoid attacker-controlled X-Forwarded-For keys growing this map without bound.
        if (counters.size() > 10_000) pruneExpiredWindows();

        Window w = counters.computeIfAbsent(key, k -> new Window());
        int remaining;
        synchronized (w) {
            long now = System.currentTimeMillis();
            if (now - w.windowStart > WINDOW_MS) {
                w.windowStart = now;
                w.count.set(0);
            }
            remaining = limit - w.count.incrementAndGet();
        }
        if (remaining < 0) {
            response.setStatus(429); // HTTP 429 Too Many Requests
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Retry-After", "60");
            response.getWriter().write("{\"error\":\"Too Many Requests\",\"message\":\"อัตราการร้องขอเกินกำหนด โปรดลองอีกครั้งในภายหลัง\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private String clientIp(HttpServletRequest req) {
        // Use the socket peer. Forwarded headers are trusted only after an explicit
        // trusted-proxy configuration exists; clients can otherwise spoof them.
        return req.getRemoteAddr();
    }

    private void pruneExpiredWindows() {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;
        counters.forEach((key, window) -> {
            if (window.windowStart < cutoff) counters.remove(key, window);
        });
    }

    private String routeClass(HttpServletRequest req) {
        String uri = req.getRequestURI();
        if (uri != null && uri.endsWith("/auth/login")) return "login";
        String method = req.getMethod();
        if ("GET".equalsIgnoreCase(method)) return "read";
        return "write";
    }

    private int limitFor(String routeClass) {
        return switch (routeClass) {
            case "login" -> 10;
            case "write" -> 60;
            default -> 200;
        };
    }

    private static final class Window {
        long windowStart = System.currentTimeMillis();
        AtomicInteger count = new AtomicInteger(0);
    }
}
