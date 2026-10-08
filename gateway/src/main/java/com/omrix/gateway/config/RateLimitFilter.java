package com.omrix.gateway.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final long WINDOW_MS = 60_000;

    private final int maxPerWindow;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${omrix.ratelimit.per-minute:20}") int maxPerWindow) {
        this.maxPerWindow = maxPerWindow;
    }

    // Sirf POST /proxy par limit lagegi
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equalsIgnoreCase(request.getMethod())
                && "/proxy".equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String client = clientKey(request);

        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().start > WINDOW_MS);
        }

        Window w = windows.computeIfAbsent(client, k -> new Window(now));
        long retryAfterSeconds = 0;
        boolean allowed;

        synchronized (w) {
            if (now - w.start >= WINDOW_MS) {
                w.start = now;
                w.count = 0;
            }
            w.count++;
            allowed = w.count <= maxPerWindow;
            if (!allowed) {
                retryAfterSeconds = Math.max(1, (WINDOW_MS - (now - w.start)) / 1000);
            }
        }

        if (allowed) {
            chain.doFilter(request, response);
            return;
        }

        logger.warn("Rate limit exceeded for {} (limit {}/min)", client, maxPerWindow);
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(
                "{\"error\":\"Too many requests. Please wait " + retryAfterSeconds
                        + " seconds and try again.\"}");
    }

    // Tunnel/proxy ke peeche asli client IP X-Forwarded-For mein aata hai
    private String clientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static class Window {
        long start;
        int count;

        Window(long start) {
            this.start = start;
        }
    }
}