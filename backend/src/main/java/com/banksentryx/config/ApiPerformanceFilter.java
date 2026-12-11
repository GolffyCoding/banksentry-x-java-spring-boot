package com.banksentryx.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

public class ApiPerformanceFilter extends OncePerRequestFilter {
    private final ApiPerformanceTracker tracker;

    public ApiPerformanceFilter(ApiPerformanceTracker tracker) { this.tracker = tracker; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path == null || !path.startsWith("/api/v1/") || path.equals("/api/v1/health")
                || path.equals("/api/v1/admin/performance");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000L;
            tracker.record(response.getStatus(), durationMs);
        }
    }
}
