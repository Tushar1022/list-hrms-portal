package com.hrms.approval;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.*;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.PermissionMatcher;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ApprovalService {

    private final ApprovalStepRepository stepRepository;
    private final ApprovalActionRepository actionRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public ApprovalService(ApprovalStepRepository stepRepository,
                           ApprovalActionRepository actionRepository,
                           UserAccountRepository userAccountRepository,
                           UserRoleRepository userRoleRepository,
                           RoleRepository roleRepository,
                           RolePermissionRepository rolePermissionRepository,
                           PermissionRepository permissionRepository,
                           NotificationService notificationService,
                           AuditService auditService,
                           DataScopeHelper dataScopeHelper) {
        this.stepRepository = stepRepository;
        this.actionRepository = actionRepository;
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public ApprovalAction initiate(String documentType, Long documentId, Long requesterId, String title) {
        List<ApprovalStep> steps = stepsFor(documentType);
        ApprovalStep first = steps.get(0);
        ApprovalAction action = new ApprovalAction();
        action.setDocumentType(documentType);
        action.setDocumentId(documentId);
        action.setRequesterId(requesterId);
        action.setStepOrder(first.getStepOrder());
        action.setStageName(first.getStageName() != null ? first.getStageName() : "Level " + first.getStepOrder());
        action.setDecision("PENDING");
        action.setTitle(title);
        ApprovalAction saved = actionRepository.save(action);
        notifyEligibleApprovers(first, documentType, documentId, title);
        return saved;
    }

    @Transactional
    public String decide(String documentType, Long documentId, String decision, String comments,
                         String approvalPermission) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!principal.hasPermission(approvalPermission)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Missing approval permission: " + approvalPermission);
        }
        String normalized = decision == null ? "" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "RETURNED").contains(normalized)) {
            throw new BusinessException("Decision must be APPROVED, REJECTED, or RETURNED");
        }
        List<ApprovalAction> history = actionRepository.findByDocumentTypeAndDocumentIdOrderByStepOrderAscIdAsc(documentType, documentId);
        ApprovalAction current = history.stream()
                .filter(a -> "PENDING".equals(a.getDecision()))
                .reduce((first, second) -> second)
                .orElseThrow(() -> new BusinessException("No pending approval step for this record"));

        if (current.getRequesterId() != null && !principal.getId().equals(current.getRequesterId())) {
            Long requesterEmployeeId = userAccountRepository.findById(current.getRequesterId())
                    .map(UserAccount::getEmployeeId).orElse(null);
            if (requesterEmployeeId != null && !dataScopeHelper.canAccessEmployee(approvalPermission, requesterEmployeeId)) {
                throw new org.springframework.security.access.AccessDeniedException("Record is outside your approval data scope");
            }
        }

        current.setDecision(normalized);
        current.setApproverId(principal.getId());
        current.setApproverName(principal.getFullName() != null ? principal.getFullName() : principal.getUsername());
        current.setComments(comments);
        actionRepository.save(current);

        auditService.logStatus("APPROVAL_" + normalized, documentType, documentId,
                current.getStageName() + ": " + normalized + (comments == null ? "" : " - " + comments));
        if (current.getRequesterId() != null) {
            notificationService.notify(current.getRequesterId(), "APPROVAL",
                    documentType + " " + normalized.toLowerCase(),
                    "Your " + documentType.toLowerCase() + " request #" + documentId + " was " + normalized.toLowerCase()
                            + (comments == null ? "" : ": " + comments),
                    null);
        }

        if ("APPROVED".equals(normalized)) {
            List<ApprovalStep> steps = stepsFor(documentType);
            Optional<ApprovalStep> next = steps.stream()
                    .filter(s -> s.getStepOrder() > current.getStepOrder()).findFirst();
            if (next.isPresent()) {
                ApprovalStep nextStep = next.get();
                ApprovalAction pending = new ApprovalAction();
                pending.setDocumentType(documentType);
                pending.setDocumentId(documentId);
                pending.setRequesterId(current.getRequesterId());
                pending.setStepOrder(nextStep.getStepOrder());
                pending.setStageName(nextStep.getStageName() != null ? nextStep.getStageName() : "Level " + nextStep.getStepOrder());
                pending.setDecision("PENDING");
                pending.setTitle(current.getTitle());
                actionRepository.save(pending);
                notifyEligibleApprovers(nextStep, documentType, documentId, current.getTitle());
                return "PENDING";
            }
            return "APPROVED";
        }
        return normalized;
    }

    @Transactional(readOnly = true)
    public List<ApprovalAction> history(String documentType, Long documentId) {
        return actionRepository.findByDocumentTypeAndDocumentIdOrderByStepOrderAscIdAsc(documentType, documentId);
    }

    @Transactional(readOnly = true)
    public List<ApprovalAction> pendingForCurrentUser(String documentType) {
        UserPrincipal p = UserDetailsServiceImpl.current();
        return actionRepository.findByDecisionOrderByIdDesc("PENDING").stream()
                .filter(a -> documentType == null || documentType.equalsIgnoreCase(a.getDocumentType()))
                .filter(a -> isEligibleApprover(a, p))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApprovalStep> stepsFor(String documentType) {
        List<ApprovalStep> configured = stepRepository.findByDocumentTypeAndActiveTrueOrderByStepOrderAsc(documentType);
        if (!configured.isEmpty()) return configured;
        ApprovalStep fallback = new ApprovalStep();
        fallback.setDocumentType(documentType);
        fallback.setStepOrder(1);
        fallback.setStageName("Default Approver");
        fallback.setPermissionCode(defaultApprovalPermission(documentType));
        fallback.setDataScope("REPORTING_LINE");
        return List.of(fallback);
    }

    public String defaultApprovalPermission(String documentType) {
        return switch (documentType.toUpperCase(Locale.ROOT)) {
            case "LEAVE" -> "LEAVE.APPROVE.REPORTING_LINE";
            case "REGULARIZATION" -> "ATTENDANCE.REGULARIZE.REPORTING_LINE";
            case "REIMBURSEMENT" -> "REIMBURSEMENT.APPROVE.REPORTING_LINE";
            case "HR_REQUEST" -> "REQUEST.APPROVE.DEPARTMENT";
            case "RECOGNITION" -> "REWARD.APPROVE.ALL";
            case "EXIT" -> "EXIT.APPROVE.DEPARTMENT";
            case "LETTER" -> "DOCUMENT.LETTER.APPROVE";
            case "SHIFT_CHANGE" -> "SCHEDULE.APPROVE.REPORTING_LINE";
            default -> "APPROVAL.DECIDE";
        };
    }

    private boolean isEligibleApprover(ApprovalAction action, UserPrincipal principal) {
        if (action.getRequesterId() != null && action.getRequesterId().equals(principal.getId())) return false;
        List<ApprovalStep> steps = stepsFor(action.getDocumentType());
        ApprovalStep step = steps.stream().filter(s -> s.getStepOrder() == action.getStepOrder()).findFirst()
                .orElse(steps.get(0));
        if (step.getRoleCode() != null && !step.getRoleCode().isBlank()
                && !principal.getRoles().contains(step.getRoleCode())) return false;
        String permission = step.getPermissionCode() != null && !step.getPermissionCode().isBlank()
                ? step.getPermissionCode() : defaultApprovalPermission(action.getDocumentType());
        return principal.hasPermission(permission);
    }

    private void notifyEligibleApprovers(ApprovalStep step, String documentType, Long documentId, String title) {
        String permission = step.getPermissionCode() != null && !step.getPermissionCode().isBlank()
                ? step.getPermissionCode() : defaultApprovalPermission(documentType);
        Set<Long> notified = new HashSet<>();
        for (UserRole ur : userRoleRepository.findAll()) {
            if (!ur.isActive()) continue;
            Role role = roleRepository.findById(ur.getRoleId()).orElse(null);
            if (role == null || !role.isActive()) continue;
            if (step.getRoleCode() != null && !step.getRoleCode().isBlank()
                    && !step.getRoleCode().equals(role.getCode())) continue;
            boolean hasPermission = rolePermissionRepository.findByRoleId(role.getId()).stream()
                    .map(rp -> permissionRepository.findById(rp.getPermissionId()).orElse(null))
                    .filter(Objects::nonNull)
                    .anyMatch(p -> PermissionMatcher.hasPermission(Set.of(p.getCode()), permission));
            if (!hasPermission) continue;
            if (notified.add(ur.getUserId())) {
                notificationService.notify(ur.getUserId(), "APPROVAL", "Approval required: " + documentType,
                        (title == null ? documentType + " #" + documentId : title)
                                + " is awaiting your review at " + step.getStageName(), null);
            }
        }
    }
}
