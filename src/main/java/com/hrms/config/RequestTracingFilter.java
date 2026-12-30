package com.hrms.config;

import com.hrms.logging.ApiExecutionContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestTracingFilter extends OncePerRequestFilter {

    private static final Logger accessLog = LoggerFactory.getLogger("com.hrms.ACCESS");
    private static final Pattern SAFE_REQ_ID = Pattern.compile("^[A-Za-z0-9_-]{6,64}$");
    private static final long SLOW_REQUEST_THRESHOLD_MS = 1000L;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        long startNanos = System.nanoTime();
        String incoming = request.getHeader("X-Request-Id");
        String requestId = (incoming != null && SAFE_REQ_ID.matcher(incoming).matches())
                ? incoming
                : UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String clientIp = extractClientIp(request);
        String fullUrl = buildFullUrl(request);

        MDC.put("requestId", requestId);
        MDC.put("clientIp", clientIp);
        MDC.put("method", request.getMethod());
        MDC.put("path", request.getRequestURI());
        ApiExecutionContext.start(requestId, request.getMethod(), fullUrl, clientIp);
        response.setHeader("X-Request-Id", requestId);

        // Baseline security headers
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        if (request.getRequestURI().startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            ApiExecutionContext.Context ctx = ApiExecutionContext.get();
            String handler = ctx != null ? ctx.getHandlerSignature() : "filter";
            int queries = ctx != null ? ctx.getQueryCount() : 0;
            String msg = String.format("%s %s | CLASS=%s | HTTP=%d | TIME=%dms | QUERIES=%d",
                    request.getMethod(), fullUrl, handler, response.getStatus(), durationMs, queries);
            if (durationMs >= SLOW_REQUEST_THRESHOLD_MS) {
                accessLog.warn("SLOW " + msg);
            } else {
                accessLog.info(msg);
            }
            ApiExecutionContext.clear();
            MDC.clear();
        }
    }

    private String buildFullUrl(HttpServletRequest request) {
        StringBuilder sb = new StringBuilder(request.getRequestURL().toString());
        String qs = request.getQueryString();
        if (qs != null && !qs.isBlank()) {
            // Redact sensitive query params if ever passed accidentally
            String safeQs = qs.replaceAll("(?i)(password|token|secret|otp|code)=[^&]*", "$1=***");
            sb.append('?').append(safeQs);
        }
        return sb.toString();
    }

    private String extractClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
