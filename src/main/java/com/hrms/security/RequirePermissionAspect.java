package com.hrms.security;

import com.hrms.audit.AuditService;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Aspect
@Component
public class RequirePermissionAspect {

    private final AuditService auditService;
    private final SecurityEventLogger securityEventLogger;

    public RequirePermissionAspect(AuditService auditService, SecurityEventLogger securityEventLogger) {
        this.auditService = auditService;
        this.securityEventLogger = securityEventLogger;
    }

    @Before("@annotation(com.hrms.security.RequirePermission) || @within(com.hrms.security.RequirePermission)")
    public void authorize(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        RequirePermission annotation = signature.getMethod().getAnnotation(RequirePermission.class);
        if (annotation == null) {
            annotation = (RequirePermission) signature.getDeclaringType().getAnnotation(RequirePermission.class);
        }
        if (annotation == null) return;

        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean allowed = Arrays.stream(annotation.value()).anyMatch(principal::hasPermission);
        String resource = signature.getDeclaringType().getSimpleName() + "." + signature.getName();
        String perms = String.join(",", annotation.value());

        if (!allowed) {
            securityEventLogger.logAccessDenied(principal.getUsername(), resource, "Missing permission: " + perms);
            auditService.log(principal.getId(), "ACCESS_DENIED", signature.getDeclaringType().getSimpleName(), null,
                    "Denied " + resource + " (missing: " + perms + ")");
            throw new AccessDeniedException("Missing required permission: " + String.join(", ", annotation.value()));
        }
        if (annotation.sensitive()) {
            String entity = annotation.sensitiveEntity().isBlank() ? signature.getDeclaringType().getSimpleName() : annotation.sensitiveEntity();
            securityEventLogger.logSensitiveAccess(principal.getUsername(), entity, null, perms);
            auditService.logSensitiveAccess(principal.getUsername(), entity, null,
                    perms, "Protected operation: " + signature.getName());
        }
    }
}
