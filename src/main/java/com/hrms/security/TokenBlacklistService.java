package com.hrms.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory JWT revocation store with automatic lazy eviction.
 * Designed behind a service boundary so it can be swapped for Redis in multi-node deployments.
 */
@Service
public class TokenBlacklistService {

    private static final Logger secLog = LoggerFactory.getLogger("com.hrms.SECURITY");
    private final Map<String, Instant> revokedTokens = new ConcurrentHashMap<>();
    private final Map<Long, Instant> userRevokedAfter = new ConcurrentHashMap<>();

    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank()) return;
        revokedTokens.put(jti, expiresAt != null ? expiresAt : Instant.now().plusSeconds(86400));
        cleanupIfLarge();
    }

    public void revokeAllForUser(Long userId) {
        if (userId == null) return;
        userRevokedAfter.put(userId, Instant.now());
        secLog.info("SECURITY_EVENT=USER_TOKENS_REVOKED userId={}", userId);
    }

    public boolean isRevoked(String jti, Long userId, Instant issuedAt) {
        if (jti != null) {
            Instant expiry = revokedTokens.get(jti);
            if (expiry != null) {
                if (expiry.isAfter(Instant.now())) {
                    return true;
                }
                revokedTokens.remove(jti);
            }
        }
        if (userId != null && issuedAt != null) {
            Instant cutoff = userRevokedAfter.get(userId);
            if (cutoff != null && issuedAt.isBefore(cutoff)) {
                return true;
            }
        }
        return false;
    }

    public int activeRevokedCount() {
        cleanup();
        return revokedTokens.size();
    }

    private void cleanupIfLarge() {
        if (revokedTokens.size() > 1000) {
            cleanup();
        }
    }

    private void cleanup() {
        Instant now = Instant.now();
        revokedTokens.entrySet().removeIf(e -> e.getValue().isBefore(now));
    }
}
