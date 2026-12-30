package com.hrms.scheduler;

import com.hrms.approval.ApprovalAction;
import com.hrms.approval.ApprovalActionRepository;
import com.hrms.approval.ApprovalStep;
import com.hrms.approval.ApprovalStepRepository;
import com.hrms.notification.Notification;
import com.hrms.notification.NotificationRepository;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class WorkflowJobs {

    private static final Logger log = LoggerFactory.getLogger("com.hrms.SCHEDULER");
    private static final Set<String> HR_ROLES = Set.of("ROLE_HR_ADMIN", "ROLE_ADMIN");
    private static final Set<String> FINANCE_ROLES = Set.of("ROLE_FINANCE", "ROLE_HR_ADMIN", "ROLE_ADMIN");
    private static final List<String> OPEN_CLAIM_STATUSES = List.of("SUBMITTED", "MANAGER_APPROVED", "FINANCE_VERIFIED");

    private final ApprovalActionRepository actionRepo;
    private final ApprovalStepRepository stepRepo;
    private final ExpenseClaimRepository claimRepo;
    private final NotificationRepository notificationRepo;
    private final SchedulerSupport support;

    @Value("${app.scheduler.approval.sla-hours:48}")
    private int approvalSlaHours = 48;

    @Value("${app.scheduler.reimbursement.sla-hours:72}")
    private int reimbursementSlaHours = 72;

    public WorkflowJobs(ApprovalActionRepository actionRepo,
                        ApprovalStepRepository stepRepo,
                        ExpenseClaimRepository claimRepo,
                        NotificationRepository notificationRepo,
                        SchedulerSupport support) {
        this.actionRepo = actionRepo;
        this.stepRepo = stepRepo;
        this.claimRepo = claimRepo;
        this.notificationRepo = notificationRepo;
        this.support = support;
    }

    @Transactional
    public int escalateApprovalSla() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(Math.max(1, approvalSlaHours));
        Map<String, List<ApprovalStep>> stepsByType = stepRepo.findAllByOrderByDocumentTypeAscStepOrderAsc().stream()
                .filter(ApprovalStep::isActive)
                .collect(Collectors.groupingBy(ApprovalStep::getDocumentType));
        List<Notification> existing = notificationRepo.findAll();
        int escalated = 0;

        for (ApprovalAction action : actionRepo.findByDecisionOrderByIdDesc("PENDING")) {
            if (action.getCreatedAt() == null || action.getCreatedAt().isAfter(cutoff)) continue;
            String docType = action.getDocumentType() == null ? "" : action.getDocumentType().toUpperCase(Locale.ROOT);
            String title = "Approval SLA Escalation: " + docType + " #" + action.getDocumentId();
            if (alreadyNotified(existing, title, action.getCreatedAt())) continue;

            List<ApprovalStep> steps = stepsByType.getOrDefault(docType, List.of());
            ApprovalStep nextStep = steps.stream()
                    .filter(s -> s.getStepOrder() > action.getStepOrder())
                    .findFirst().orElse(null);
            Set<Long> targets = nextStep != null && nextStep.getRoleCode() != null
                    ? support.roleUserIds(Set.of(nextStep.getRoleCode()))
                    : support.roleUserIds(HR_ROLES);
            if (targets.isEmpty()) targets = support.roleUserIds(HR_ROLES);
            String stepLabel = nextStep == null ? "HR review" : nextStep.getStageName();
            String message = SchedulerSupport.truncate(docType + " #" + action.getDocumentId()
                    + " has been pending for more than " + approvalSlaHours
                    + " hour(s) at " + (action.getStageName() == null ? "approval" : action.getStageName())
                    + "; escalated to " + stepLabel + ".", 900);
            for (Long userId : targets) {
                support.notifyUser(userId, "APPROVAL", title, message, "/approvals");
            }
            if (action.getRequesterId() != null) {
                support.notifyUser(action.getRequesterId(), "APPROVAL", "Approval delayed: " + docType + " #" + action.getDocumentId(),
                        message, "/approvals");
            }
            log.warn("APPROVAL_SLA_ESCALATION type={} documentId={} step={} targets={}",
                    docType, action.getDocumentId(), action.getStepOrder(), targets.size());
            escalated++;
        }
        return escalated;
    }

    @Transactional(readOnly = true)
    public int pendingApprovalReminders() {
        Map<String, List<ApprovalStep>> stepsByType = stepRepo.findAllByOrderByDocumentTypeAscStepOrderAsc().stream()
                .filter(ApprovalStep::isActive)
                .collect(Collectors.groupingBy(ApprovalStep::getDocumentType));
        Map<Long, List<ApprovalAction>> byUser = new LinkedHashMap<>();
        for (ApprovalAction action : actionRepo.findByDecisionOrderByIdDesc("PENDING")) {
            String docType = action.getDocumentType() == null ? "" : action.getDocumentType().toUpperCase(Locale.ROOT);
            Set<Long> recipients = new LinkedHashSet<>();
            if (action.getApproverId() != null) {
                recipients.add(action.getApproverId());
            } else {
                List<ApprovalStep> steps = stepsByType.getOrDefault(docType, List.of());
                ApprovalStep step = steps.stream()
                        .filter(s -> s.getStepOrder() == action.getStepOrder())
                        .findFirst().orElse(null);
                if (step != null && step.getRoleCode() != null) {
                    recipients.addAll(support.roleUserIds(Set.of(step.getRoleCode())));
                }
            }
            for (Long userId : recipients) {
                byUser.computeIfAbsent(userId, id -> new ArrayList<>()).add(action);
            }
        }
        int sent = 0;
        for (Map.Entry<Long, List<ApprovalAction>> entry : byUser.entrySet()) {
            List<ApprovalAction> actions = entry.getValue();
            String detail = actions.stream()
                    .limit(20)
                    .map(a -> a.getDocumentType() + " #" + a.getDocumentId())
                    .collect(Collectors.joining(", "));
            support.notifyUser(entry.getKey(), "APPROVAL", "Pending approvals digest",
                    SchedulerSupport.truncate("You have " + actions.size() + " pending approval(s): " + detail, 900),
                    "/approvals");
            sent++;
        }
        return sent;
    }

    @Transactional
    public int watchReimbursementSla() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(Math.max(1, reimbursementSlaHours));
        List<Notification> existing = notificationRepo.findAll();
        Set<Long> financeUsers = support.roleUserIds(FINANCE_ROLES);
        int flagged = 0;
        for (ExpenseClaim claim : claimRepo.findByStatusInOrderByCreatedAtAsc(OPEN_CLAIM_STATUSES)) {
            if (claim.getCreatedAt() == null || claim.getCreatedAt().isAfter(cutoff)) continue;
            String title = "Reimbursement SLA alert: " + claim.getClaimNumber();
            if (alreadyNotified(existing, title, claim.getCreatedAt())) continue;
            String message = SchedulerSupport.truncate("Claim " + claim.getClaimNumber()
                    + " (" + claim.getTitle() + ") has been pending for more than " + reimbursementSlaHours
                    + " hours in status " + claim.getStatus() + ".", 900);
            for (Long userId : financeUsers) {
                support.notifyUser(userId, "REIMBURSEMENT", title, message, "/reimbursements");
            }
            support.notifyEmployee(claim.getEmployeeId(), "REIMBURSEMENT", title, message, "/reimbursements");
            log.warn("REIMBURSEMENT_SLA_BREACH claim={} status={} createdAt={}",
                    claim.getClaimNumber(), claim.getStatus(), claim.getCreatedAt());
            flagged++;
        }
        return flagged;
    }

    private static boolean alreadyNotified(List<Notification> existing, String title, LocalDateTime since) {
        return existing.stream()
                .anyMatch(n -> title.equals(n.getTitle())
                        && n.getCreatedAt() != null
                        && (since == null || !n.getCreatedAt().isBefore(since)));
    }
}
