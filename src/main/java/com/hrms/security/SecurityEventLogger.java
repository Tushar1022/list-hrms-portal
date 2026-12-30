package com.hrms.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Centralized structured security event logger writing to dedicated com.hrms.SECURITY appender.
 */
@Component
public class SecurityEventLogger {

    private static final Logger secLog = LoggerFactory.getLogger("com.hrms.SECURITY");

    public void logAuthSuccess(String username, Long userId, String method) {
        secLog.info("SECURITY_EVENT=AUTH_SUCCESS method={} username={} userId={} ip={} reqId={}",
                safe(method), safe(username), userId, ip(), reqId());
    }

    public void logAuthFailure(String username, String reason) {
        secLog.warn("SECURITY_EVENT=AUTH_FAILURE username={} reason=\"{}\" ip={} reqId={}",
                safe(username), safe(reason), ip(), reqId());
    }

    public void logAccountLocked(String username, int attempts) {
        secLog.warn("SECURITY_EVENT=ACCOUNT_LOCKED username={} failedAttempts={} ip={} reqId={}",
                safe(username), attempts, ip(), reqId());
    }

    public void logLogout(String username, Long userId) {
        secLog.info("SECURITY_EVENT=LOGOUT username={} userId={} ip={} reqId={}",
                safe(username), userId, ip(), reqId());
    }

    public void logInvalidToken(String reason, String path) {
        secLog.warn("SECURITY_EVENT=INVALID_TOKEN reason=\"{}\" path={} ip={} reqId={}",
                safe(reason), safe(path), ip(), reqId());
    }

    public void logAccessDenied(String username, String resource, String detail) {
        secLog.warn("SECURITY_EVENT=ACCESS_DENIED username={} resource={} detail=\"{}\" ip={} reqId={}",
                safe(username), safe(resource), safe(detail), ip(), reqId());
    }

    public void logRateLimited(String path, String clientKey, int limit) {
        secLog.warn("SECURITY_EVENT=RATE_LIMIT_EXCEEDED path={} client={} limit={} reqId={}",
                safe(path), safe(clientKey), limit, reqId());
    }

    public void logSensitiveAccess(String username, String entity, Long entityId, String fields) {
        secLog.info("SECURITY_EVENT=SENSITIVE_ACCESS username={} entity={} entityId={} fields={} ip={} reqId={}",
                safe(username), safe(entity), entityId, safe(fields), ip(), reqId());
    }

    public void logPasswordEvent(String event, String username, Long userId) {
        secLog.info("SECURITY_EVENT={} username={} userId={} ip={} reqId={}",
                safe(event), safe(username), userId, ip(), reqId());
    }

    public void logFileValidationFailure(String filename, String reason) {
        secLog.warn("SECURITY_EVENT=FILE_REJECTED filename=\"{}\" reason=\"{}\" user={} ip={} reqId={}",
                safe(filename), safe(reason), MDC.get("username"), ip(), reqId());
    }

    private String ip() {
        String v = MDC.get("clientIp");
        return v == null ? "unknown" : v;
    }

    private String reqId() {
        String v = MDC.get("requestId");
        return v == null ? "none" : v;
    }

    private String safe(String v) {
        if (v == null) return "";
        return v.replace("\r", " ").replace("\n", " ").replace("\"", "'");
    }
}
