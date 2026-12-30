package com.hrms.audit;

import com.hrms.common.BaseEntity;
import com.hrms.rbac.UserAccount;
import com.hrms.rbac.UserAccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;
    private final SensitiveAccessLogRepository sensitiveAccessLogRepository;
    private final UserAccountRepository userAccountRepository;

    public AuditService(AuditLogRepository auditLogRepository,
                        SensitiveAccessLogRepository sensitiveAccessLogRepository,
                        UserAccountRepository userAccountRepository) {
        this.auditLogRepository = auditLogRepository;
        this.sensitiveAccessLogRepository = sensitiveAccessLogRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long userId, String action, String entityType, Long entityId, String description) {
        try {
            UserAccount actor = userId != null ? userAccountRepository.findById(userId).orElse(null) : null;
            AuditLog entry = new AuditLog(actor, action, entityType, entityId, truncate(description, 900));
            entry.setIpAddress(currentIp());
            entry.setUserAgent(currentUserAgent());
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Could not write audit log for {}: {}", action, ex.getMessage());
        }
    }

    public void log(Long userId, String action, String entityType, Long entityId, String description,
                    String ipAddress, String userAgent) {
        try {
            UserAccount actor = userId != null ? userAccountRepository.findById(userId).orElse(null) : null;
            AuditLog entry = new AuditLog(actor, action, entityType, entityId, truncate(description, 900));
            entry.setIpAddress(ipAddress);
            entry.setUserAgent(truncate(userAgent, 300));
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Could not write audit log for {}: {}", action, ex.getMessage());
        }
    }

    public void logCurrent(String action, String entityType, Long entityId, String description) {
        Long userId = null;
        try {
            userId = com.hrms.security.UserDetailsServiceImpl.current().getId();
        } catch (Exception ignored) {
        }
        log(userId, action, entityType, entityId, description);
    }

    public void logCreate(BaseEntity entity, String entityType) {
        logCurrent(entityType + ".CREATE", entityType, entity.getId(), "Created " + entityType + " #" + entity.getId());
    }

    public void logUpdate(BaseEntity entity, String entityType) {
        logCurrent(entityType + ".UPDATE", entityType, entity.getId(), "Updated " + entityType + " #" + entity.getId());
    }

    public void logStatus(String action, String entityType, Long entityId, String description) {
        logCurrent(entityType + "." + action, entityType, entityId, description);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logSensitiveAccess(String actor, String entityType, Long entityId, String fieldsAccessed, String reason) {
        try {
            SensitiveAccessLog entry = new SensitiveAccessLog();
            entry.setActor(actor != null ? actor : BaseEntity.currentActor());
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setFieldsAccessed(truncate(fieldsAccessed, 80));
            entry.setReason(truncate(reason, 500));
            sensitiveAccessLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Could not write sensitive access log: {}", ex.getMessage());
        }
    }

    public static String currentIp() {
        try {
            var attrs = RequestContextHolder.getRequestAttributes();
            if (attrs instanceof ServletRequestAttributes sra) {
                String forwarded = sra.getRequest().getHeader("X-Forwarded-For");
                return forwarded != null && !forwarded.isBlank()
                        ? forwarded.split(",")[0].trim() : sra.getRequest().getRemoteAddr();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static String currentUserAgent() {
        try {
            var attrs = RequestContextHolder.getRequestAttributes();
            if (attrs instanceof ServletRequestAttributes sra) {
                HttpServletRequest req = sra.getRequest();
                String ua = req.getHeader("User-Agent");
                return ua != null && ua.length() > 300 ? ua.substring(0, 300) : ua;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String truncate(String value, int max) {
        return value == null ? null : (value.length() <= max ? value : value.substring(0, max));
    }
}
