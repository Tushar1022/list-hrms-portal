package com.hrms.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserDetailsServiceImpl userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;
    private final SecurityEventLogger securityEventLogger;

    public JwtAuthenticationFilter(JwtUtils jwtUtils,
                                   UserDetailsServiceImpl userDetailsService,
                                   TokenBlacklistService tokenBlacklistService,
                                   SecurityEventLogger securityEventLogger) {
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.securityEventLogger = securityEventLogger;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            Claims claims = jwtUtils.parseClaimsSafe(token);
            if (claims == null || claims.getExpiration() == null || !claims.getExpiration().after(new Date())) {
                securityEventLogger.logInvalidToken("Malformed or expired JWT", request.getRequestURI());
            } else {
                String username = claims.getSubject();
                String jti = claims.getId();
                Object uidObj = claims.get("uid");
                Long uid = uidObj instanceof Number n ? n.longValue() : null;
                Instant issuedAt = claims.getIssuedAt() != null ? claims.getIssuedAt().toInstant() : null;

                if (tokenBlacklistService.isRevoked(jti, uid, issuedAt)) {
                    securityEventLogger.logInvalidToken("Revoked JWT used", request.getRequestURI());
                } else {
                    try {
                        UserPrincipal principal = (UserPrincipal) userDetailsService.loadUserByUsername(username);
                        if (principal.isEnabled()) {
                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                            MDC.put("username", principal.getUsername());
                            if (principal.getId() != null) MDC.put("userId", String.valueOf(principal.getId()));
                        } else {
                            securityEventLogger.logInvalidToken("Disabled account token used: " + username, request.getRequestURI());
                        }
                    } catch (Exception ex) {
                        SecurityContextHolder.clearContext();
                        securityEventLogger.logInvalidToken("Account resolution failed for token", request.getRequestURI());
                    }
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
