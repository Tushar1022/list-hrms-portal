package com.hrms.scheduler;

import com.hrms.audit.AuditLogRepository;
import com.hrms.audit.SensitiveAccessLogRepository;
import com.hrms.document.EmployeeDocument;
import com.hrms.document.EmployeeDocumentRepository;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.lifecycle.ProbationRecord;
import com.hrms.lifecycle.ProbationRecordRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.AccountToken;
import com.hrms.rbac.AccountTokenRepository;
import com.hrms.rbac.UserAccount;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.util.StringFormatUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

@Service
public class HrmsAutomationScheduler {

    private static final Logger schedLog = LoggerFactory.getLogger("com.hrms.SCHEDULER");
    private static final Logger secLog = LoggerFactory.getLogger("com.hrms.SECURITY");

    public record JobMeta(String key, String name, String cron, String description, JobCategory category) {
    }

    private static final List<JobMeta> JOB_METAS = List.of(
            new JobMeta("document-expiry-alerts", "Document Expiry Alerts", "0 0 8 * * *",
                    "Finds active documents expiring within 30 days and notifies employees.", JobCategory.COMPLIANCE),
            new JobMeta("overdue-training-sweeper", "Overdue Training Sweeper", "0 0 1 * * *",
                    "Marks past-due incomplete training assignments as OVERDUE and sends reminders.", JobCategory.LIFECYCLE),
            new JobMeta("probation-review-reminders", "Probation Review Reminders", "0 30 8 * * *",
                    "Alerts managers for employees whose probation ends within 14 days.", JobCategory.LIFECYCLE),
            new JobMeta("unlock-expired-accounts", "Unlock Expired Account Lockouts", "0 */15 * * * *",
                    "Clears temporary lockouts after the cooldown window expires.", JobCategory.SECURITY),
            new JobMeta("cleanup-expired-tokens", "Expired Token Cleanup", "0 5 * * * *",
                    "Deletes expired or used MFA and password-reset tokens.", JobCategory.SECURITY),
            new JobMeta("ensure-leave-balances", "Ensure Annual Leave Balances", "0 0 2 1 * *",
                    "Creates missing current-year leave balances for active employees.", JobCategory.LEAVE),
            new JobMeta("weekly-security-digest", "Weekly Security Digest", "0 0 3 * * SUN",
                    "Logs a 7-day security summary digest (failed logins, lockouts, denials, PII reads).", JobCategory.SECURITY),
            new JobMeta("attendance-absentee-auto-mark", "Attendance Absentee Auto-Mark", "0 30 19 * * *",
                    "Marks active employees with no punch or approved leave on past working days as ABSENT.", JobCategory.ATTENDANCE),
            new JobMeta("attendance-daily-reconciliation", "Attendance Daily Reconciliation", "0 15 2 * * *",
                    "Derives check-in, check-out, work hours and late minutes from punch events for the previous day.", JobCategory.ATTENDANCE),
            new JobMeta("attendance-late-arrival-digest", "Attendance Late Arrival Digest", "0 0 9 * * *",
                    "Summarizes late arrivals and early departures and notifies reporting managers.", JobCategory.ATTENDANCE),
            new JobMeta("leave-accrual-monthly", "Monthly Leave Accrual", "0 10 1 1 * *",
                    "Accrues monthly leave entitlements per leave policy and leave type using BigDecimal.", JobCategory.LEAVE),
            new JobMeta("leave-carryforward-year-end", "Year-End Leave Carry Forward", "0 20 2 1 1 *",
                    "Carries forward capped unused leave balances from the prior year into the current year.", JobCategory.LEAVE),
            new JobMeta("leave-lapse-sweeper", "Leave Lapse Sweeper", "0 40 2 * * *",
                    "Lapses expired carry-forward balances and caps carry-forward to configured policy limits.", JobCategory.LEAVE),
            new JobMeta("leave-balance-reconciliation", "Leave Balance Reconciliation", "0 50 2 * * *",
                    "Recomputes used and pending leave from leave request statuses and corrects balance drift.", JobCategory.LEAVE),
            new JobMeta("approval-sla-escalation", "Approval SLA Escalation", "0 0 * * * *",
                    "Escalates approval actions pending beyond the configured SLA to the next approver or HR.", JobCategory.WORKFLOW),
            new JobMeta("approval-pending-reminders", "Approval Pending Reminders", "0 30 9 * * *",
                    "Sends daily digests of pending approval counts to approvers.", JobCategory.WORKFLOW),
            new JobMeta("reimbursement-sla-watch", "Reimbursement SLA Watch", "0 45 9 * * *",
                    "Flags expense claims pending longer than 72 hours and alerts finance and HR.", JobCategory.WORKFLOW),
            new JobMeta("payroll-input-precheck", "Payroll Input Precheck", "0 0 4 * * *",
                    "Validates that all active employees have an effective active salary record before payroll runs.", JobCategory.PAYROLL),
            new JobMeta("payslip-draft-generator", "Payslip Draft Generator", "0 15 4 * * *",
                    "Creates draft payslips for payroll lines belonging to open payroll periods.", JobCategory.PAYROLL),
            new JobMeta("shift-roster-auto-publish", "Shift Roster Auto-Publish", "0 0 6 * * MON",
                    "Publishes draft shift assignments effective within the next 7 days and notifies employees.", JobCategory.WORKFLOW),
            new JobMeta("training-due-reminders", "Training Due Reminders", "0 10 9 * * *",
                    "Notifies employees 3 days before a training assignment due date.", JobCategory.LIFECYCLE),
            new JobMeta("onboarding-task-escalation", "Onboarding Task Escalation", "0 20 9 * * *",
                    "Escalates overdue onboarding tasks to HR administrators.", JobCategory.LIFECYCLE),
            new JobMeta("exit-clearance-reminders", "Exit Clearance Reminders", "0 30 9 * * *",
                    "Reminds clearance owners of pending tasks for exits within 7 days.", JobCategory.LIFECYCLE),
            new JobMeta("exit-final-settlement-prep", "Exit Final Settlement Prep", "0 40 9 * * *",
                    "Ensures draft final settlement inputs exist for exits with last working date within 10 days.", JobCategory.LIFECYCLE),
            new JobMeta("employee-milestone-notifications", "Employee Milestone Notifications", "0 0 8 * * *",
                    "Sends birthday and work anniversary notifications to employees.", JobCategory.ENGAGEMENT),
            new JobMeta("weekly-hr-digest", "Weekly HR Digest", "0 0 8 * * MON",
                    "Sends weekly HR metrics (joiners, pending leaves, claims, approvals, requests, exits) to HR admins.", JobCategory.ENGAGEMENT),
            new JobMeta("monthly-compliance-snapshot", "Monthly Compliance Snapshot", "0 30 1 1 * *",
                    "Logs a monthly compliance audit summary and notifies HR and auditors.", JobCategory.COMPLIANCE),
            new JobMeta("notification-retention-cleanup", "Notification Retention Cleanup", "0 20 3 * * *",
                    "Deletes read notifications older than 30 days.", JobCategory.MAINTENANCE),
            new JobMeta("audit-retention-purge", "Audit Retention Purge", "0 40 3 * * *",
                    "Purges audit logs older than the configured retention window (default 365 days).", JobCategory.MAINTENANCE),
            new JobMeta("data-integrity-check", "Data Integrity Check", "0 0 5 * * *",
                    "Detects missing user accounts, orphaned salary/leave records and pending approvals for inactive employees.", JobCategory.MONITORING),
            new JobMeta("system-health-check", "System Health Check", "0 */30 * * * *",
                    "Verifies database connectivity, storage writability and 24-hour scheduled job failure rate.", JobCategory.MONITORING),
            new JobMeta("announcement-auto-publish", "Scheduled Announcement Publisher", "0 */15 * * * *",
                    "Publishes announcements whose scheduled publish time has arrived.", JobCategory.ENGAGEMENT)
    );

    private static final Map<String, JobMeta> JOB_META_BY_KEY;

    static {
        Map<String, JobMeta> map = new LinkedHashMap<>();
        for (JobMeta meta : JOB_METAS) map.put(meta.key(), meta);
        JOB_META_BY_KEY = Collections.unmodifiableMap(map);
    }

    private final ScheduledJobLogRepository jobLogRepo;
    private final EmployeeDocumentRepository documentRepo;
    private final CourseAssignmentRepository assignmentRepo;
    private final ProbationRecordRepository probationRepo;
    private final UserAccountRepository userRepo;
    private final AccountTokenRepository tokenRepo;
    private final EmployeeRepository employeeRepo;
    private final LeaveTypeRepository leaveTypeRepo;
    private final LeaveBalanceRepository leaveBalanceRepo;
    private final AuditLogRepository auditLogRepo;
    private final SensitiveAccessLogRepository sensitiveLogRepo;
    private final NotificationService notificationService;
    private final AttendanceJobs attendanceJobs;
    private final LeaveJobs leaveJobs;
    private final WorkflowJobs workflowJobs;
    private final PayrollJobs payrollJobs;
    private final LifecycleJobs lifecycleJobs;
    private final EngagementJobs engagementJobs;
    private final MaintenanceJobs maintenanceJobs;

    public HrmsAutomationScheduler(ScheduledJobLogRepository jobLogRepo,
                                   EmployeeDocumentRepository documentRepo,
                                   CourseAssignmentRepository assignmentRepo,
                                   ProbationRecordRepository probationRepo,
                                   UserAccountRepository userRepo,
                                   AccountTokenRepository tokenRepo,
                                   EmployeeRepository employeeRepo,
                                   LeaveTypeRepository leaveTypeRepo,
                                   LeaveBalanceRepository leaveBalanceRepo,
                                   AuditLogRepository auditLogRepo,
                                   SensitiveAccessLogRepository sensitiveLogRepo,
                                   NotificationService notificationService,
                                   AttendanceJobs attendanceJobs,
                                   LeaveJobs leaveJobs,
                                   WorkflowJobs workflowJobs,
                                   PayrollJobs payrollJobs,
                                   LifecycleJobs lifecycleJobs,
                                   EngagementJobs engagementJobs,
                                   MaintenanceJobs maintenanceJobs) {
        this.jobLogRepo = jobLogRepo;
        this.documentRepo = documentRepo;
        this.assignmentRepo = assignmentRepo;
        this.probationRepo = probationRepo;
        this.userRepo = userRepo;
        this.tokenRepo = tokenRepo;
        this.employeeRepo = employeeRepo;
        this.leaveTypeRepo = leaveTypeRepo;
        this.leaveBalanceRepo = leaveBalanceRepo;
        this.auditLogRepo = auditLogRepo;
        this.sensitiveLogRepo = sensitiveLogRepo;
        this.notificationService = notificationService;
        this.attendanceJobs = attendanceJobs;
        this.leaveJobs = leaveJobs;
        this.workflowJobs = workflowJobs;
        this.payrollJobs = payrollJobs;
        this.lifecycleJobs = lifecycleJobs;
        this.engagementJobs = engagementJobs;
        this.maintenanceJobs = maintenanceJobs;
    }

    public List<JobMeta> registeredJobs() {
        return JOB_METAS;
    }

    @Scheduled(cron = "${app.cron.document-expiry:0 0 8 * * *}")
    public void cronDocumentExpiryAlerts() {
        runByKey("document-expiry-alerts", "CRON");
    }

    @Scheduled(cron = "${app.cron.overdue-training:0 0 1 * * *}")
    public void cronOverdueTrainingSweeper() {
        runByKey("overdue-training-sweeper", "CRON");
    }

    @Scheduled(cron = "${app.cron.probation-reminders:0 30 8 * * *}")
    public void cronProbationReviewReminders() {
        runByKey("probation-review-reminders", "CRON");
    }

    @Scheduled(cron = "${app.cron.unlock-accounts:0 */15 * * * *}")
    public void cronUnlockExpiredAccounts() {
        runByKey("unlock-expired-accounts", "CRON");
    }

    @Scheduled(cron = "${app.cron.cleanup-tokens:0 5 * * * *}")
    public void cronCleanupExpiredTokens() {
        runByKey("cleanup-expired-tokens", "CRON");
    }

    @Scheduled(cron = "${app.cron.ensure-leave-balances:0 0 2 1 * *}")
    public void cronEnsureLeaveBalances() {
        runByKey("ensure-leave-balances", "CRON");
    }

    @Scheduled(cron = "${app.cron.weekly-security-digest:0 0 3 * * SUN}")
    public void cronWeeklySecurityDigest() {
        runByKey("weekly-security-digest", "CRON");
    }

    @Scheduled(cron = "${app.cron.attendance-absentee-auto-mark:0 30 19 * * *}")
    public void cronAttendanceAbsenteeAutoMark() {
        runByKey("attendance-absentee-auto-mark", "CRON");
    }

    @Scheduled(cron = "${app.cron.attendance-daily-reconciliation:0 15 2 * * *}")
    public void cronAttendanceDailyReconciliation() {
        runByKey("attendance-daily-reconciliation", "CRON");
    }

    @Scheduled(cron = "${app.cron.attendance-late-arrival-digest:0 0 9 * * *}")
    public void cronAttendanceLateArrivalDigest() {
        runByKey("attendance-late-arrival-digest", "CRON");
    }

    @Scheduled(cron = "${app.cron.leave-accrual-monthly:0 10 1 1 * *}")
    public void cronLeaveAccrualMonthly() {
        runByKey("leave-accrual-monthly", "CRON");
    }

    @Scheduled(cron = "${app.cron.leave-carryforward-year-end:0 20 2 1 1 *}")
    public void cronLeaveCarryforwardYearEnd() {
        runByKey("leave-carryforward-year-end", "CRON");
    }

    @Scheduled(cron = "${app.cron.leave-lapse-sweeper:0 40 2 * * *}")
    public void cronLeaveLapseSweeper() {
        runByKey("leave-lapse-sweeper", "CRON");
    }

    @Scheduled(cron = "${app.cron.leave-balance-reconciliation:0 50 2 * * *}")
    public void cronLeaveBalanceReconciliation() {
        runByKey("leave-balance-reconciliation", "CRON");
    }

    @Scheduled(cron = "${app.cron.approval-sla-escalation:0 0 * * * *}")
    public void cronApprovalSlaEscalation() {
        runByKey("approval-sla-escalation", "CRON");
    }

    @Scheduled(cron = "${app.cron.approval-pending-reminders:0 30 9 * * *}")
    public void cronApprovalPendingReminders() {
        runByKey("approval-pending-reminders", "CRON");
    }

    @Scheduled(cron = "${app.cron.reimbursement-sla-watch:0 45 9 * * *}")
    public void cronReimbursementSlaWatch() {
        runByKey("reimbursement-sla-watch", "CRON");
    }

    @Scheduled(cron = "${app.cron.payroll-input-precheck:0 0 4 * * *}")
    public void cronPayrollInputPrecheck() {
        runByKey("payroll-input-precheck", "CRON");
    }

    @Scheduled(cron = "${app.cron.payslip-draft-generator:0 15 4 * * *}")
    public void cronPayslipDraftGenerator() {
        runByKey("payslip-draft-generator", "CRON");
    }

    @Scheduled(cron = "${app.cron.shift-roster-auto-publish:0 0 6 * * MON}")
    public void cronShiftRosterAutoPublish() {
        runByKey("shift-roster-auto-publish", "CRON");
    }

    @Scheduled(cron = "${app.cron.training-due-reminders:0 10 9 * * *}")
    public void cronTrainingDueReminders() {
        runByKey("training-due-reminders", "CRON");
    }

    @Scheduled(cron = "${app.cron.onboarding-task-escalation:0 20 9 * * *}")
    public void cronOnboardingTaskEscalation() {
        runByKey("onboarding-task-escalation", "CRON");
    }

    @Scheduled(cron = "${app.cron.exit-clearance-reminders:0 30 9 * * *}")
    public void cronExitClearanceReminders() {
        runByKey("exit-clearance-reminders", "CRON");
    }

    @Scheduled(cron = "${app.cron.exit-final-settlement-prep:0 40 9 * * *}")
    public void cronExitFinalSettlementPrep() {
        runByKey("exit-final-settlement-prep", "CRON");
    }

    @Scheduled(cron = "${app.cron.employee-milestone-notifications:0 0 8 * * *}")
    public void cronEmployeeMilestoneNotifications() {
        runByKey("employee-milestone-notifications", "CRON");
    }

    @Scheduled(cron = "${app.cron.weekly-hr-digest:0 0 8 * * MON}")
    public void cronWeeklyHrDigest() {
        runByKey("weekly-hr-digest", "CRON");
    }

    @Scheduled(cron = "${app.cron.monthly-compliance-snapshot:0 30 1 1 * *}")
    public void cronMonthlyComplianceSnapshot() {
        runByKey("monthly-compliance-snapshot", "CRON");
    }

    @Scheduled(cron = "${app.cron.notification-retention-cleanup:0 20 3 * * *}")
    public void cronNotificationRetentionCleanup() {
        runByKey("notification-retention-cleanup", "CRON");
    }

    @Scheduled(cron = "${app.cron.audit-retention-purge:0 40 3 * * *}")
    public void cronAuditRetentionPurge() {
        runByKey("audit-retention-purge", "CRON");
    }

    @Scheduled(cron = "${app.cron.data-integrity-check:0 0 5 * * *}")
    public void cronDataIntegrityCheck() {
        runByKey("data-integrity-check", "CRON");
    }

    @Scheduled(cron = "${app.cron.system-health-check:0 */30 * * * *}")
    public void cronSystemHealthCheck() {
        runByKey("system-health-check", "CRON");
    }

    @Scheduled(cron = "${app.cron.announcement-auto-publish:0 */15 * * * *}")
    public void cronAnnouncementAutoPublish() {
        runByKey("announcement-auto-publish", "CRON");
    }

    public ScheduledJobLog triggerManually(String jobKey) {
        return runByKey(jobKey, "MANUAL");
    }

    private ScheduledJobLog runByKey(String jobKey, String triggerType) {
        JobMeta meta = JOB_META_BY_KEY.get(jobKey);
        if (meta == null) throw new IllegalArgumentException("Unknown scheduled job: " + jobKey);
        return runJob(meta.key(), meta.name(), triggerType, taskFor(jobKey));
    }

    private Supplier<Integer> taskFor(String jobKey) {
        return switch (jobKey) {
            case "document-expiry-alerts" -> this::doDocumentExpiryAlerts;
            case "overdue-training-sweeper" -> this::doOverdueTrainingSweep;
            case "probation-review-reminders" -> this::doProbationReminders;
            case "unlock-expired-accounts" -> this::doUnlockExpiredAccounts;
            case "cleanup-expired-tokens" -> this::doCleanupExpiredTokens;
            case "ensure-leave-balances" -> this::doEnsureLeaveBalances;
            case "weekly-security-digest" -> this::doWeeklySecurityDigest;
            case "attendance-absentee-auto-mark" -> attendanceJobs::markAbsentees;
            case "attendance-daily-reconciliation" -> attendanceJobs::reconcileDaily;
            case "attendance-late-arrival-digest" -> attendanceJobs::lateArrivalDigest;
            case "leave-accrual-monthly" -> leaveJobs::accrueMonthly;
            case "leave-carryforward-year-end" -> leaveJobs::carryForwardYearEnd;
            case "leave-lapse-sweeper" -> leaveJobs::lapseExpiredBalances;
            case "leave-balance-reconciliation" -> leaveJobs::reconcileBalances;
            case "approval-sla-escalation" -> workflowJobs::escalateApprovalSla;
            case "approval-pending-reminders" -> workflowJobs::pendingApprovalReminders;
            case "reimbursement-sla-watch" -> workflowJobs::watchReimbursementSla;
            case "payroll-input-precheck" -> payrollJobs::precheckInputs;
            case "payslip-draft-generator" -> payrollJobs::generateDraftPayslips;
            case "shift-roster-auto-publish" -> lifecycleJobs::publishDraftShifts;
            case "training-due-reminders" -> lifecycleJobs::trainingDueReminders;
            case "onboarding-task-escalation" -> lifecycleJobs::escalateOnboardingTasks;
            case "exit-clearance-reminders" -> lifecycleJobs::exitClearanceReminders;
            case "exit-final-settlement-prep" -> lifecycleJobs::prepareFinalSettlements;
            case "employee-milestone-notifications" -> lifecycleJobs::milestoneNotifications;
            case "weekly-hr-digest" -> engagementJobs::weeklyHrDigest;
            case "monthly-compliance-snapshot" -> engagementJobs::monthlyComplianceSnapshot;
            case "notification-retention-cleanup" -> maintenanceJobs::cleanupReadNotifications;
            case "audit-retention-purge" -> maintenanceJobs::purgeAuditLogs;
            case "data-integrity-check" -> maintenanceJobs::checkDataIntegrity;
            case "system-health-check" -> maintenanceJobs::systemHealthCheck;
            case "announcement-auto-publish" -> engagementJobs::publishScheduledAnnouncements;
            default -> throw new IllegalArgumentException("Unknown scheduled job: " + jobKey);
        };
    }

    @Transactional
    protected int doDocumentExpiryAlerts() {
        LocalDate today = LocalDate.now();
        List<EmployeeDocument> expiring = documentRepo
                .findByActiveTrueAndExpiryDateBetweenOrderByExpiryDateAsc(today, today.plusDays(30));
        int notified = 0;
        for (EmployeeDocument doc : expiring) {
            Optional<UserAccount> user = userRepo.findByEmployeeId(doc.getEmployeeId());
            if (user.isPresent()) {
                notificationService.notify(user.get().getId(), "DOCUMENT_EXPIRY",
                        "Document expiring soon",
                        "Your document '" + doc.getTitle() + "' expires on " + doc.getExpiryDate() + ".",
                        "/documents");
                notified++;
            }
        }
        return notified;
    }

    @Transactional
    protected int doOverdueTrainingSweep() {
        LocalDate today = LocalDate.now();
        List<CourseAssignment> all = assignmentRepo.findAll();
        int updated = 0;
        for (CourseAssignment a : all) {
            if (!a.isActive() || a.getDueDate() == null) continue;
            if (!a.getDueDate().isBefore(today)) continue;
            if (Set.of("COMPLETED", "OVERDUE").contains(String.valueOf(a.getStatus()).toUpperCase(Locale.ROOT))) continue;
            a.setStatus("OVERDUE");
            assignmentRepo.save(a);
            userRepo.findByEmployeeId(a.getEmployeeId()).ifPresent(u ->
                    notificationService.notify(u.getId(), "TRAINING",
                            "Training assignment overdue",
                            "Course assignment #" + a.getId() + " passed its due date (" + a.getDueDate() + ").",
                            "/self/training"));
            updated++;
        }
        return updated;
    }

    @Transactional
    protected int doProbationReminders() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(14);
        int alerted = 0;
        for (ProbationRecord rec : probationRepo.findAll()) {
            if (!rec.isActive() || rec.getEndDate() == null) continue;
            if (rec.getConfirmedOn() != null) continue;
            if (!rec.getEndDate().isBefore(today) && !rec.getEndDate().isAfter(horizon)) {
                Employee emp = employeeRepo.findById(rec.getEmployeeId()).orElse(null);
                if (emp != null && emp.getReportingManagerId() != null) {
                    userRepo.findByEmployeeId(emp.getReportingManagerId()).ifPresent(mgr ->
                            notificationService.notify(mgr.getId(), "LIFECYCLE",
                                    "Probation review due soon",
                                    emp.getFullName() + "'s probation ends on " + rec.getEndDate() + ".",
                                    "/employees/" + emp.getId()));
                    alerted++;
                }
            }
        }
        return alerted;
    }

    @Transactional
    protected int doUnlockExpiredAccounts() {
        LocalDateTime now = LocalDateTime.now();
        int unlocked = 0;
        for (UserAccount acc : userRepo.findAll()) {
            if (acc.getLockedUntil() != null && acc.getLockedUntil().isBefore(now)) {
                acc.setLockedUntil(null);
                acc.setFailedLoginAttempts(0);
                userRepo.save(acc);
                secLog.info("SECURITY_EVENT=AUTO_UNLOCK username={} userId={}", acc.getUsername(), acc.getId());
                unlocked++;
            }
        }
        return unlocked;
    }

    @Transactional
    protected int doCleanupExpiredTokens() {
        LocalDateTime now = LocalDateTime.now();
        List<AccountToken> stale = tokenRepo.findAll().stream()
                .filter(t -> t.isUsed() || (t.getExpiresAt() != null && t.getExpiresAt().isBefore(now)))
                .toList();
        if (!stale.isEmpty()) tokenRepo.deleteAll(stale);
        return stale.size();
    }

    @Transactional
    protected int doEnsureLeaveBalances() {
        int year = LocalDate.now().getYear();
        List<Employee> employees = employeeRepo.findAll().stream().filter(Employee::isActive).toList();
        List<LeaveType> types = leaveTypeRepo.findAll().stream().filter(LeaveType::isActive).toList();
        int created = 0;
        for (Employee e : employees) {
            for (LeaveType t : types) {
                boolean exists = leaveBalanceRepo
                        .findByEmployeeIdAndLeaveTypeIdAndYear(e.getId(), t.getId(), year).isPresent();
                if (!exists) {
                    LeaveBalance b = new LeaveBalance();
                    b.setEmployeeId(e.getId());
                    b.setLeaveTypeId(t.getId());
                    b.setYear(year);
                    b.setEntitlement(BigDecimal.valueOf(t.getMaxDaysPerYear()));
                    b.setAccrued(BigDecimal.ZERO);
                    b.setUsed(BigDecimal.ZERO);
                    b.setPending(BigDecimal.ZERO);
                    b.setCarriedForward(BigDecimal.ZERO);
                    b.setAdjusted(BigDecimal.ZERO);
                    b.setActive(true);
                    leaveBalanceRepo.save(b);
                    created++;
                }
            }
        }
        return created;
    }

    @Transactional(readOnly = true)
    protected int doWeeklySecurityDigest() {
        LocalDateTime since = LocalDateTime.now().minusDays(7);
        long total = auditLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), since));
        long failed = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "USER_LOGIN_FAILED")));
        long lockouts = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "ACCOUNT_LOCKED")));
        long denied = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "ACCESS_DENIED")));
        long sensitive = sensitiveLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), since));
        secLog.info("SECURITY_EVENT=WEEKLY_DIGEST days=7 total={} failedLogins={} lockouts={} accessDenied={} sensitiveReads={}",
                total, failed, lockouts, denied, sensitive);
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private ScheduledJobLog runJob(String key, String name, String triggerType, Supplier<Integer> task) {
        LocalDateTime started = LocalDateTime.now();
        long t0 = System.nanoTime();
        ScheduledJobLog entry = new ScheduledJobLog();
        entry.setJobKey(key);
        entry.setJobName(name);
        entry.setTriggerType(triggerType);
        entry.setStartedAt(started);
        entry.setStatus("RUNNING");

        try {
            int count = task.get();
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            entry.setFinishedAt(LocalDateTime.now());
            entry.setDurationMs(ms);
            entry.setStatus("SUCCESS");
            entry.setRecordsProcessed(count);
            entry.setSummary("Processed " + count + " record(s) in " + ms + "ms");
            schedLog.info("JOB={} | TRIGGER={} | STATUS=SUCCESS | RECORDS={} | TIME={}ms",
                    key, triggerType, count, ms);
        } catch (Exception ex) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            entry.setFinishedAt(LocalDateTime.now());
            entry.setDurationMs(ms);
            entry.setStatus("FAILED");
            entry.setErrorMessage(StringFormatUtil.safeTruncate(ex.getMessage(), 950));
            schedLog.error("JOB={} | TRIGGER={} | STATUS=FAILED | TIME={}ms | ERR=\"{}\"",
                    key, triggerType, ms, ex.getMessage());
        }
        return jobLogRepo.save(entry);
    }
}
