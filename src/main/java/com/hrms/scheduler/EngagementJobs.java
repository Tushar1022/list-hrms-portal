package com.hrms.scheduler;

import com.hrms.announcement.Announcement;
import com.hrms.announcement.AnnouncementRepository;
import com.hrms.approval.ApprovalActionRepository;
import com.hrms.document.EmployeeDocumentRepository;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.exitmanagement.ExitRequestRepository;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.lifecycle.OnboardingTask;
import com.hrms.lifecycle.OnboardingTaskRepository;
import com.hrms.payroll.EmployeeSalaryRepository;
import com.hrms.payroll.PayrollPeriodRepository;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.request.HRRequestRepository;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class EngagementJobs {

    private static final Logger log = LoggerFactory.getLogger("com.hrms.SCHEDULER");
    private static final Set<String> HR_ROLES = Set.of("ROLE_HR_ADMIN", "ROLE_HR_EXECUTIVE", "ROLE_ADMIN");
    private static final Set<String> AUDIT_ROLES = Set.of("ROLE_AUDITOR", "ROLE_HR_ADMIN", "ROLE_ADMIN");
    private static final Set<String> OPEN_CLAIM_STATUSES = Set.of("SUBMITTED", "MANAGER_APPROVED", "FINANCE_VERIFIED");
    private static final Set<String> OPEN_REQUEST_STATUSES = Set.of("PENDING", "IN_PROGRESS");
    private static final Set<String> FINISHED_TRAINING = Set.of("COMPLETED", "OVERDUE", "CANCELLED");

    private final LeaveRequestRepository leaveRequestRepo;
    private final ExpenseClaimRepository claimRepo;
    private final HRRequestRepository hrRequestRepo;
    private final ApprovalActionRepository approvalActionRepo;
    private final ExitRequestRepository exitRequestRepo;
    private final EmployeeDocumentRepository documentRepo;
    private final CourseAssignmentRepository courseAssignmentRepo;
    private final OnboardingTaskRepository onboardingTaskRepo;
    private final EmployeeSalaryRepository salaryRepo;
    private final PayrollPeriodRepository periodRepo;
    private final AnnouncementRepository announcementRepo;
    private final UserAccountRepository userRepo;
    private final SchedulerSupport support;

    public EngagementJobs(LeaveRequestRepository leaveRequestRepo,
                          ExpenseClaimRepository claimRepo,
                          HRRequestRepository hrRequestRepo,
                          ApprovalActionRepository approvalActionRepo,
                          ExitRequestRepository exitRequestRepo,
                          EmployeeDocumentRepository documentRepo,
                          CourseAssignmentRepository courseAssignmentRepo,
                          OnboardingTaskRepository onboardingTaskRepo,
                          EmployeeSalaryRepository salaryRepo,
                          PayrollPeriodRepository periodRepo,
                          AnnouncementRepository announcementRepo,
                          UserAccountRepository userRepo,
                          SchedulerSupport support) {
        this.leaveRequestRepo = leaveRequestRepo;
        this.claimRepo = claimRepo;
        this.hrRequestRepo = hrRequestRepo;
        this.approvalActionRepo = approvalActionRepo;
        this.exitRequestRepo = exitRequestRepo;
        this.documentRepo = documentRepo;
        this.courseAssignmentRepo = courseAssignmentRepo;
        this.onboardingTaskRepo = onboardingTaskRepo;
        this.salaryRepo = salaryRepo;
        this.periodRepo = periodRepo;
        this.announcementRepo = announcementRepo;
        this.userRepo = userRepo;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public int weeklyHrDigest() {
        LocalDate today = LocalDate.now();
        LocalDate weekAgo = today.minusDays(7);
        LocalDate nextWeek = today.plusDays(7);
        long newJoiners = support.activeEmployees().stream()
                .filter(e -> e.getJoiningDate() != null
                        && !e.getJoiningDate().isBefore(weekAgo) && !e.getJoiningDate().isAfter(today))
                .count();
        long pendingLeaves = leaveRequestRepo.findByStatus("PENDING").size();
        long pendingClaims = claimRepo.findByStatusInOrderByCreatedAtAsc(OPEN_CLAIM_STATUSES).size();
        long pendingRequests = hrRequestRepo.findByStatusInOrderByCreatedAtAsc(OPEN_REQUEST_STATUSES).size();
        long pendingApprovals = approvalActionRepo.findByDecisionOrderByIdDesc("PENDING").size();
        List<ExitRequest> exits = exitRequestRepo.findAll();
        long upcomingExits = exits.stream()
                .filter(e -> e.getLastWorkingDate() != null
                        && !e.getLastWorkingDate().isBefore(today) && !e.getLastWorkingDate().isAfter(nextWeek))
                .count();
        long recentExits = exits.stream()
                .filter(e -> e.getCreatedAt() != null && !e.getCreatedAt().toLocalDate().isBefore(weekAgo))
                .count();
        String message = "Weekly HR metrics (through " + today + "): new joiners=" + newJoiners
                + ", pending leaves=" + pendingLeaves + ", pending claims=" + pendingClaims
                + ", pending HR requests=" + pendingRequests + ", pending approvals=" + pendingApprovals
                + ", upcoming exits (7d)=" + upcomingExits + ", recent exit requests (7d)=" + recentExits + ".";
        log.info("WEEKLY_HR_DIGEST {}", message);
        Set<Long> recipients = support.roleUserIds(HR_ROLES);
        for (Long userId : recipients) {
            support.notifyUser(userId, "HR_DIGEST", "Weekly HR Digest", message, "/dashboard");
        }
        return recipients.size();
    }

    @Transactional(readOnly = true)
    public int monthlyComplianceSnapshot() {
        LocalDate today = LocalDate.now();
        long activeEmployees = support.activeEmployees().size();
        long missingAccounts = support.activeEmployees().stream()
                .filter(e -> userRepo.findByEmployeeId(e.getId()).isEmpty())
                .count();
        long expiringDocs = documentRepo
                .findByActiveTrueAndExpiryDateBetweenOrderByExpiryDateAsc(today, today.plusDays(30)).size();
        long overdueTraining = courseAssignmentRepo.findAll().stream()
                .filter(CourseAssignment::isActive)
                .filter(a -> a.getDueDate() != null && a.getDueDate().isBefore(today))
                .filter(a -> !FINISHED_TRAINING.contains(SchedulerSupport.statusOf(a.getStatus())))
                .count();
        long overdueOnboarding = onboardingTaskRepo.findAll().stream()
                .filter(OnboardingTask::isActive)
                .filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today))
                .filter(t -> Set.of("PENDING", "IN_PROGRESS").contains(SchedulerSupport.statusOf(t.getStatus())))
                .count();
        long pendingApprovals = approvalActionRepo.findByDecisionOrderByIdDesc("PENDING").size();
        long activeSalaries = salaryRepo.findByStatus("ACTIVE").size();
        long openPeriods = periodRepo.findAll().stream()
                .filter(p -> "OPEN".equals(SchedulerSupport.statusOf(p.getStatus()))
                        || "DRAFT".equals(SchedulerSupport.statusOf(p.getStatus())))
                .count();
        long findings = missingAccounts + expiringDocs + overdueTraining + overdueOnboarding + pendingApprovals;
        String message = "Monthly compliance snapshot (" + today + "): activeEmployees=" + activeEmployees
                + ", employeesWithoutAccounts=" + missingAccounts + ", documentsExpiring30d=" + expiringDocs
                + ", overdueTraining=" + overdueTraining + ", overdueOnboarding=" + overdueOnboarding
                + ", pendingApprovals=" + pendingApprovals + ", activeSalaryRecords=" + activeSalaries
                + ", openPayrollPeriods=" + openPeriods + ", totalFindings=" + findings + ".";
        log.info("COMPLIANCE_SNAPSHOT {}", message);
        Set<Long> recipients = support.roleUserIds(AUDIT_ROLES);
        for (Long userId : recipients) {
            support.notifyUser(userId, "COMPLIANCE", "Monthly Compliance Snapshot", message, "/compliance");
        }
        return (int) Math.min(Integer.MAX_VALUE, findings);
    }

    @Transactional
    public int publishScheduledAnnouncements() {
        LocalDateTime now = LocalDateTime.now();
        int published = 0;
        for (Announcement announcement : announcementRepo.findAll()) {
            if (!announcement.isActive() || announcement.isPublished() || announcement.getPublishAt() == null) continue;
            if (announcement.getPublishAt().isAfter(now)) continue;
            if (announcement.getExpiresAt() != null && announcement.getExpiresAt().isBefore(now)) continue;
            announcement.setPublished(true);
            announcementRepo.save(announcement);
            published++;
        }
        return published;
    }
}
