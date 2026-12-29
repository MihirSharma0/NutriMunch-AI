package com.nutrition.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight, memory-bounded in-memory rate limiter designed for small containers (e.g. 512 MB RAM).
 * Protects authentication endpoints from brute-force / email spam and AI endpoints from quota abuse.
 */
@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_BUCKETS = 4096;

    private static final Set<String> AUTH_LIMITED_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/forgot-password",
            "/api/auth/resend-otp",
            "/api/auth/verify-otp"
    );

    private final int authMaxPerMinute;
    private final int aiMaxPerMinute;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${app.rate-limit.auth-per-minute:15}") int authMaxPerMinute,
            @Value("${app.rate-limit.ai-per-minute:20}") int aiMaxPerMinute) {
        this.authMaxPerMinute = authMaxPerMinute;
        this.aiMaxPerMinute = aiMaxPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String uri = request.getRequestURI();
        int limit;
        String scope;
        if (AUTH_LIMITED_PATHS.contains(uri)) {
            limit = authMaxPerMinute;
            scope = "auth";
        } else if (uri != null && uri.startsWith("/api/ai/")) {
            limit = aiMaxPerMinute;
            scope = "ai";
        } else {
            filterChain.doFilter(request, response);
            return;
        }

        String clientKey = resolveClientKey(request, scope);
        long now = System.currentTimeMillis();
        evictIfOversized(now);

        Bucket bucket = buckets.compute(clientKey, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= WINDOW_MILLIS) {
                return new Bucket(now, 1);
            }
            existing.count++;
            return existing;
        });

        if (bucket.count > limit) {
            long retryAfterSec = Math.max(1L, (WINDOW_MILLIS - (now - bucket.windowStart) + 999L) / 1000L);
            log.warn("Rate limit exceeded for scope={} path={} retryAfter={}s", scope, uri, retryAfterSec);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSec));
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\","
                    + "\"message\":\"Too many requests. Please wait " + retryAfterSec + " seconds and try again.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientKey(HttpServletRequest request, String scope) {
        if ("ai".equals(scope)) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getName() != null
                    && !"anonymousUser".equals(auth.getName())) {
                return scope + ":u:" + auth.getName();
            }
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();
        return scope + ":ip:" + (ip == null ? "unknown" : ip);
    }

    private void evictIfOversized(long now) {
        if (buckets.size() < MAX_BUCKETS) {
            return;
        }
        Iterator<Map.Entry<String, Bucket>> it = buckets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bucket> entry = it.next();
            if (now - entry.getValue().windowStart >= WINDOW_MILLIS) {
                it.remove();
            }
        }
        // Hard cap fallback: never exceed MAX_BUCKETS under synthetic IP floods.
        if (buckets.size() >= MAX_BUCKETS) {
            buckets.clear();
        }
    }

    private static final class Bucket {
        final long windowStart;
        int count;

        Bucket(long windowStart, int count) {
            this.windowStart = windowStart;
            this.count = count;
        }
    }
}
