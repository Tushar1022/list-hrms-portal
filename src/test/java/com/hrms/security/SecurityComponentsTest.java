package com.hrms.security;

import com.hrms.common.CsvExporter;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityComponentsTest {

    @Test
    void jwtContainsJtiIssuerAndUidAndValidates() {
        JwtUtils jwt = new JwtUtils("UnitTestSecretKeyThatIsDefinitelyLongEnoughForHmac256!", 60_000L);
        String token = jwt.generateToken("alice", 42L);
        assertTrue(jwt.validateToken(token));
        assertEquals("alice", jwt.extractUsername(token));
        assertEquals(42L, jwt.extractUserId(token));
        assertNotNull(jwt.extractJti(token));
        assertNotNull(jwt.extractIssuedAt(token));
        assertNotNull(jwt.extractExpiration(token));
        assertFalse(jwt.validateToken(token + "tampered"));
    }

    @Test
    void tokenBlacklistRevokesByJtiAndByUserCutoff() {
        TokenBlacklistService svc = new TokenBlacklistService();
        svc.revoke("jti-1", Instant.now().plusSeconds(300));
        assertTrue(svc.isRevoked("jti-1", 1L, Instant.now()));
        assertFalse(svc.isRevoked("jti-2", 1L, Instant.now()));

        Instant issuedBefore = Instant.now().minusSeconds(10);
        svc.revokeAllForUser(99L);
        assertTrue(svc.isRevoked("jti-3", 99L, issuedBefore));
        assertFalse(svc.isRevoked("jti-3", 100L, issuedBefore));
    }

    @Test
    void csvExporterNeutralizesFormulaInjectionAndSetsNosniff() {
        List<Map<String, Object>> rows = List.of(
                Map.of("name", "=CMD|' /C calc'!A0", "note", "+1+1"),
                Map.of("name", "Safe Name", "note", "@SUM(A1)")
        );
        ResponseEntity<byte[]> resp = CsvExporter.csv("evil\r\n.csv", rows,
                Map.entry("Name", r -> ((Map<?, ?>) r).get("name")),
                Map.entry("Note", r -> ((Map<?, ?>) r).get("note")));
        assertEquals("nosniff", resp.getHeaders().getFirst("X-Content-Type-Options"));
        String body = new String(resp.getBody(), StandardCharsets.UTF_8);
        assertTrue(body.contains("\"'=CMD"));
        assertTrue(body.contains("\"'+1+1\""));
        assertTrue(body.contains("\"'@SUM(A1)\""));
        assertFalse(resp.getHeaders().getFirst("Content-Disposition").contains("\r"));
    }
}
