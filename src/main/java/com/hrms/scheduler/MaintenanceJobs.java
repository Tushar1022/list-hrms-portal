package com.hrms.scheduler;

import com.hrms.approval.ApprovalActionRepository;
import com.hrms.audit.AuditLog;
import com.hrms.audit.AuditLogRepository;
import com.hrms.employee.Employee;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.notification.Notification;
import com.hrms.notification.NotificationRepository;
import com.hrms.payroll.EmployeeSalaryRepository;
import com.hrms.rbac.UserAccount;
import com.hrms.rbac.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MaintenanceJobs {

    private static final Logger log = LoggerFactory.getLogger("com.hrms.SCHEDULER");
    private static final Set<String> HR_ROLES = Set.of("ROLE_HR_ADMIN", "ROLE_ADMIN");

    private final NotificationRepository notificationRepo;
    private final ScheduledJobLogRepository jobLogRepo;
    private final AuditLogRepository auditLogRepo;
    private final UserAccountRepository userRepo;
    private final EmployeeSalaryRepository salaryRepo;
    private final LeaveBalanceRepository balanceRepo;
    private final LeaveTypeRepository leaveTypeRepo;
    private final ApprovalActionRepository approvalActionRepo;
    private final SchedulerSupport support;
    private final DataSource dataSource;

    @Value("${app.retention.notification-days:30}")
    private int notificationRetentionDays = 30;

    @Value("${app.retention.audit-days:365}")
    private int auditRetentionDays = 365;

    @Value("${app.storage.path:./storage}")
    private String storagePath = "./storage";

    @Value("${app.scheduler.health.max-failure-rate:25}")
    private double maxFailureRate = 25.0;

    public MaintenanceJobs(NotificationRepository notificationRepo,
                           ScheduledJobLogRepository jobLogRepo,
                           AuditLogRepository auditLogRepo,
                           UserAccountRepository userRepo,
                           EmployeeSalaryRepository salaryRepo,
                           LeaveBalanceRepository balanceRepo,
                           LeaveTypeRepository leaveTypeRepo,
                           ApprovalActionRepository approvalActionRepo,
                           SchedulerSupport support,
                           DataSource dataSource) {
        this.notificationRepo = notificationRepo;
        this.jobLogRepo = jobLogRepo;
        this.auditLogRepo = auditLogRepo;
        this.userRepo = userRepo;
        this.salaryRepo = salaryRepo;
        this.balanceRepo = balanceRepo;
        this.leaveTypeRepo = leaveTypeRepo;
        this.approvalActionRepo = approvalActionRepo;
        this.support = support;
        this.dataSource = dataSource;
    }

    @Transactional
    public int cleanupReadNotifications() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(1, notificationRetentionDays));
        List<Notification> stale = notificationRepo.findAll().stream()
                .filter(Notification::isRead)
                .filter(n -> n.getCreatedAt() != null && n.getCreatedAt().isBefore(cutoff))
                .toList();
        if (!stale.isEmpty()) notificationRepo.deleteAll(stale);
        return stale.size();
    }

    @Transactional
    public int purgeAuditLogs() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(1, auditRetentionDays));
        List<AuditLog> stale = auditLogRepo.findAll((r, q, cb) -> cb.lessThan(r.get("createdAt"), cutoff));
        if (!stale.isEmpty()) auditLogRepo.deleteAll(stale);
        return stale.size();
    }

    @Transactional(readOnly = true)
    public int checkDataIntegrity() {
        Map<Long, Employee> employees = support.employeeMap();
        Map<Long, Long> accountEmployeeToUser = userRepo.findAll().stream()
                .filter(u -> u.getEmployeeId() != null)
                .collect(Collectors.toMap(UserAccount::getEmployeeId, UserAccount::getId, (a, b) -> a));
        Set<Long> leaveTypeIds = new HashSet<>(leaveTypeRepo.findAll().stream()
                .map(lt -> lt.getId()).filter(id -> id != null).toList());

        List<String> missingAccounts = employees.values().stream()
                .filter(Employee::isActive)
                .filter(e -> !accountEmployeeToUser.containsKey(e.getId()))
                .map(e -> e.getEmployeeCode() + " (#" + e.getId() + ")")
                .toList();
        List<String> orphanSalaries = salaryRepo.findAll().stream()
                .filter(s -> s.getEmployeeId() != null && !employees.containsKey(s.getEmployeeId()))
                .map(s -> "salary #" + s.getId() + " -> employee #" + s.getEmployeeId())
                .toList();
        List<String> orphanBalances = balanceRepo.findAll().stream()
                .filter(b -> (b.getEmployeeId() != null && !employees.containsKey(b.getEmployeeId()))
                        || (b.getLeaveTypeId() != null && !leaveTypeIds.contains(b.getLeaveTypeId())))
                .map(b -> "balance #" + b.getId() + " -> employee #" + b.getEmployeeId()
                        + ", type #" + b.getLeaveTypeId())
                .toList();
        Set<Long> inactiveUserIds = employees.values().stream()
                .filter(e -> !e.isActive() || (e.getEmploymentStatus() != null
                        && !"ACTIVE".equalsIgnoreCase(e.getEmploymentStatus())))
                .map(Employee::getId)
                .map(accountEmployeeToUser::get)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        List<String> inactivePendingApprovals = approvalActionRepo.findByDecisionOrderByIdDesc("PENDING").stream()
                .filter(a -> a.getRequesterId() != null && inactiveUserIds.contains(a.getRequesterId()))
                .map(a -> a.getDocumentType() + " #" + a.getDocumentId())
                .toList();

        int findings = missingAccounts.size() + orphanSalaries.size() + orphanBalances.size()
                + inactivePendingApprovals.size();
        if (findings > 0) {
            String detail = "missingAccounts=" + missingAccounts.size()
                    + ", orphanSalaries=" + orphanSalaries.size()
                    + ", orphanBalances=" + orphanBalances.size()
                    + ", inactivePendingApprovals=" + inactivePendingApprovals.size();
            log.warn("DATA_INTEGRITY_FINDINGS {} | accounts={} | salaries={} | balances={} | approvals={}",
                    detail,
                    SchedulerSupport.truncate(String.join("; ", missingAccounts), 250),
                    SchedulerSupport.truncate(String.join("; ", orphanSalaries), 250),
                    SchedulerSupport.truncate(String.join("; ", orphanBalances), 250),
                    SchedulerSupport.truncate(String.join("; ", inactivePendingApprovals), 250));
            support.notifyRoles(HR_ROLES, "DATA_INTEGRITY", "Data integrity findings detected", detail,
                    "/admin/scheduler");
        } else {
            log.info("DATA_INTEGRITY_OK no anomalies detected");
        }
        return findings;
    }

    @Transactional(readOnly = true)
    public int systemHealthCheck() {
        int issues = 0;
        boolean dbHealthy = false;
        try (var connection = dataSource.getConnection()) {
            dbHealthy = connection.isValid(2) && salaryRepo.count() >= 0;
        } catch (Exception ex) {
            log.error("SYSTEM_HEALTH db check failed: {}", ex.getMessage());
            issues++;
        }
        boolean storageWritable = false;
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            Files.createDirectories(root);
            storageWritable = Files.isWritable(root);
        } catch (Exception ex) {
            log.error("SYSTEM_HEALTH storage check failed for {}: {}", storagePath, ex.getMessage());
        }
        if (!storageWritable) issues++;

        LocalDateTime since = LocalDateTime.now().minusHours(24);
        long failed = jobLogRepo.count((r, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(r.get("startedAt"), since),
                cb.equal(r.get("status"), "FAILED")));
        long total = jobLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("startedAt"), since));
        double failureRate = total == 0 ? 0.0 : (failed * 100.0) / total;
        if (total >= 4 && failureRate > maxFailureRate) issues++;
        log.info("SYSTEM_HEALTH db={} storageWritable={} jobs24h={} failed24h={} failureRate={:.2f}% issues={}",
                dbHealthy, storageWritable, total, failed, failureRate, issues);
        return issues;
    }
}
