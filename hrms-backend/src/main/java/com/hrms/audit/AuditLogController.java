package com.hrms.audit;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import com.hrms.security.TokenBlacklistService;
import org.springframework.data.domain.*;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/audit")
@RequirePermission("AUDIT.VIEW.ALL")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;
    private final SensitiveAccessLogRepository sensitiveAccessLogRepository;
    private final TokenBlacklistService tokenBlacklistService;

    public AuditLogController(AuditLogRepository auditLogRepository,
                              SensitiveAccessLogRepository sensitiveAccessLogRepository,
                              TokenBlacklistService tokenBlacklistService) {
        this.auditLogRepository = auditLogRepository;
        this.sensitiveAccessLogRepository = sensitiveAccessLogRepository;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @GetMapping("/logs")
    public ApiResponse<PageResponse<AuditLog>> search(@RequestParam MultiValueMap<String, String> params) {
        int page = parseInt(params.getFirst("page"), 0);
        int size = parseInt(params.getFirst("size"), 25);
        String search = params.getFirst("search");
        String action = params.getFirst("action");
        String entityType = params.getFirst("entityType");
        String actor = params.getFirst("actor");
        LocalDate from = parseDate(params.getFirst("fromDate"));
        LocalDate to = parseDate(params.getFirst("toDate"));
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditLog> result = auditLogRepository.findAll((root, q, cb) -> {
            var preds = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (search != null && !search.isBlank()) {
                String s = "%" + search.toLowerCase() + "%";
                preds.add(cb.or(cb.like(cb.lower(root.get("action")), s),
                        cb.like(cb.lower(root.get("entityType")), s),
                        cb.like(cb.lower(root.get("description")), s),
                        cb.like(cb.lower(root.get("actor")), s)));
            }
            if (action != null && !action.isBlank()) preds.add(cb.like(cb.lower(root.get("action")), action.toLowerCase() + "%"));
            if (entityType != null && !entityType.isBlank()) preds.add(cb.equal(root.get("entityType"), entityType));
            if (actor != null && !actor.isBlank()) preds.add(cb.like(cb.lower(root.get("actor")), "%" + actor.toLowerCase() + "%"));
            if (from != null) preds.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
            if (to != null) preds.add(cb.lessThanOrEqualTo(root.get("createdAt"), to.atTime(LocalTime.MAX)));
            return cb.and(preds.toArray(new jakarta.persistence.criteria.Predicate[0]));
        }, pageable);
        return ApiResponse.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast()));
    }

    @GetMapping("/sensitive-access")
    public ApiResponse<PageResponse<SensitiveAccessLog>> sensitiveAccess(@RequestParam(defaultValue = "0") int page,
                                                                         @RequestParam(defaultValue = "25") int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "id"));
        Page<SensitiveAccessLog> result = sensitiveAccessLogRepository.findAll(pageable);
        return ApiResponse.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast()));
    }

    @GetMapping("/security-summary")
    public ApiResponse<Map<String, Object>> securitySummary(@RequestParam(defaultValue = "7") int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(Math.max(1, Math.min(90, days)));
        long totalEvents = auditLogRepository.count((root, q, cb) ->
                cb.greaterThanOrEqualTo(root.get("createdAt"), since));
        long failedLogins = auditLogRepository.count((root, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("createdAt"), since),
                cb.equal(root.get("action"), "USER_LOGIN_FAILED")));
        long lockouts = auditLogRepository.count((root, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("createdAt"), since),
                cb.equal(root.get("action"), "ACCOUNT_LOCKED")));
        long accessDenied = auditLogRepository.count((root, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("createdAt"), since),
                cb.equal(root.get("action"), "ACCESS_DENIED")));
        long sensitiveReads = sensitiveAccessLogRepository.count((root, q, cb) ->
                cb.greaterThanOrEqualTo(root.get("createdAt"), since));
        long accessChanges = auditLogRepository.count((root, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("createdAt"), since),
                cb.like(root.get("action"), "ACCESS.%")));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("windowDays", days);
        summary.put("totalEvents", totalEvents);
        summary.put("failedLogins", failedLogins);
        summary.put("accountLockouts", lockouts);
        summary.put("accessDenied", accessDenied);
        summary.put("sensitiveReads", sensitiveReads);
        summary.put("accessChanges", accessChanges);
        summary.put("revokedTokensActive", tokenBlacklistService.activeRevokedCount());
        summary.put("generatedAt", LocalDateTime.now().toString());
        return ApiResponse.ok(summary);
    }

    @GetMapping("/status")
    @RequirePermission("SYSTEM.SETTINGS.VIEW")
    public ApiResponse<Map<String, Object>> operationalStatus() {
        Runtime rt = Runtime.getRuntime();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("service", "organization-hrms-portal");
        status.put("database", "MySQL");
        status.put("javaVersion", System.getProperty("java.version"));
        status.put("availableProcessors", rt.availableProcessors());
        status.put("usedMemoryMb", (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        status.put("maxMemoryMb", rt.maxMemory() / (1024 * 1024));
        status.put("revokedTokensActive", tokenBlacklistService.activeRevokedCount());
        status.put("timestamp", LocalDateTime.now().toString());
        return ApiResponse.ok(status);
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDate.parse(value);
        } catch (Exception ex) {
            return null;
        }
    }
}
