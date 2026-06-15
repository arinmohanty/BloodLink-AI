package com.bloodlink.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window per-IP limiter for unauthenticated surfaces (auth + public).
 * Deliberately dependency-free and in-memory: per-instance limits are acceptable
 * at v1 scale; Nginx adds coarse IP limits in front (architecture §6), and a
 * Redis-backed Bucket4j drops in here if replicas ever need shared counters.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String pathPrefix, int limit, Duration window) {}

    private static final Rule[] RULES = {
            new Rule("/api/v1/auth/login", 10, Duration.ofMinutes(1)),
            new Rule("/api/v1/auth/register", 5, Duration.ofMinutes(1)),
            new Rule("/api/v1/auth/forgot-password", 3, Duration.ofMinutes(1)),
            new Rule("/api/v1/auth/resend-verification", 3, Duration.ofMinutes(1)),
            new Rule("/api/v1/public/emergency-requests", 3, Duration.ofMinutes(5)),
            new Rule("/api/v1/public/", 60, Duration.ofMinutes(1)),
    };

    private record Window(long startMillis, AtomicInteger count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        for (Rule rule : RULES) {
            if (path.startsWith(rule.pathPrefix())) {
                if (!allow(rule, clientIp(request))) {
                    reject(response, rule);
                    return;
                }
                break;   // most-specific rule first; one rule per request
            }
        }
        chain.doFilter(request, response);
    }

    private boolean allow(Rule rule, String ip) {
        String key = rule.pathPrefix() + "|" + ip;
        long now = System.currentTimeMillis();
        Window window = windows.compute(key, (k, w) ->
                (w == null || now - w.startMillis() >= rule.window().toMillis())
                        ? new Window(now, new AtomicInteger(0))
                        : w);
        boolean allowed = window.count().incrementAndGet() <= rule.limit();
        if (windows.size() > 50_000) {
            windows.clear();   // crude memory guard; acceptable failure mode (brief reset)
        }
        return allowed;
    }

    private void reject(HttpServletResponse response, Rule rule) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(rule.window().toSeconds()));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("""
                {"type":"https://bloodlink.ai/errors/rate-limited","title":"Too many requests",
                 "status":429,"code":"RATE_LIMITED","detail":"Slow down and retry shortly."}""");
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }
}
