package com.hrms.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrms.common.ApiResponse;
import com.hrms.security.SecurityEventLogger;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Sliding-window IP rate limiter for authentication endpoints (brute-force protection).
 * Uses an in-memory map suitable for single-node deployment; swap to Redis bucket4j for clusters.
 */
@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final Set<String> AUTH_LIMITED_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/mfa/verify",
            "/api/auth/forgot-password",
            "/api/auth/reset-password"
    );

    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();
    private final SecurityEventLogger securityEventLogger;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int authMaxRequests;
    private final long windowMs;

    public RateLimitingFilter(SecurityEventLogger securityEventLogger,
                              ObjectMapper objectMapper,
                              @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
                              @Value("${app.security.rate-limit.auth-max-per-minute:20}") int authMaxRequests,
                              @Value("${app.security.rate-limit.window-seconds:60}") long windowSeconds) {
        this.securityEventLogger = securityEventLogger;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.authMaxRequests = Math.max(5, authMaxRequests);
        this.windowMs = Math.max(10, windowSeconds) * 1000L;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        if (!AUTH_LIMITED_PATHS.contains(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = MDC.get("clientIp");
        if (clientIp == null || clientIp.isBlank()) {
            clientIp = request.getRemoteAddr();
        }
        String key = clientIp + ":" + path;
        long now = Instant.now().toEpochMilli();
        long cutoff = now - windowMs;

        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= authMaxRequests) {
                long retryAfterSec = Math.max(1, (timestamps.peekFirst() + windowMs - now) / 1000L);
                securityEventLogger.logRateLimited(path, clientIp, authMaxRequests);
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader("Retry-After", String.valueOf(retryAfterSec));
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(),
                        ApiResponse.error("Too many requests. Please wait " + retryAfterSec + " seconds and try again."));
                return;
            }
            timestamps.addLast(now);
        }

        if (requestWindows.size() > 5000) {
            requestWindows.entrySet().removeIf(e -> e.getValue().isEmpty() || e.getValue().peekLast() < cutoff);
        }

        filterChain.doFilter(request, response);
    }
}
