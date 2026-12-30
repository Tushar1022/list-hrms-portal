package com.hrms.scheduler;

import com.hrms.employee.Employee;
import com.hrms.exitmanagement.ClearanceTask;
import com.hrms.exitmanagement.ClearanceTaskRepository;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.exitmanagement.ExitRequestRepository;
import com.hrms.exitmanagement.FinalSettlementInput;
import com.hrms.exitmanagement.FinalSettlementRepository;
import com.hrms.lifecycle.OnboardingTask;
import com.hrms.lifecycle.OnboardingTaskRepository;
import com.hrms.schedule.ShiftAssignment;
import com.hrms.schedule.ShiftAssignmentRepository;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class LifecycleJobs {

    private static final Set<String> HR_ROLES = Set.of("ROLE_HR_ADMIN", "ROLE_HR_EXECUTIVE", "ROLE_ADMIN");
    private static final Set<String> CLOSED_EXIT_STATUSES = Set.of("CANCELLED", "REJECTED", "COMPLETED");
    private static final Set<String> FINISHED_TRAINING = Set.of("COMPLETED", "OVERDUE", "CANCELLED");
    private static final Set<String> PENDING_TASK_STATUSES = Set.of("PENDING", "IN_PROGRESS");

    private final ShiftAssignmentRepository shiftAssignmentRepo;
    private final CourseAssignmentRepository courseAssignmentRepo;
    private final OnboardingTaskRepository onboardingTaskRepo;
    private final ExitRequestRepository exitRequestRepo;
    private final ClearanceTaskRepository clearanceTaskRepo;
    private final FinalSettlementRepository settlementRepo;
    private final SchedulerSupport support;

    public LifecycleJobs(ShiftAssignmentRepository shiftAssignmentRepo,
                         CourseAssignmentRepository courseAssignmentRepo,
                         OnboardingTaskRepository onboardingTaskRepo,
                         ExitRequestRepository exitRequestRepo,
                         ClearanceTaskRepository clearanceTaskRepo,
                         FinalSettlementRepository settlementRepo,
                         SchedulerSupport support) {
        this.shiftAssignmentRepo = shiftAssignmentRepo;
        this.courseAssignmentRepo = courseAssignmentRepo;
        this.onboardingTaskRepo = onboardingTaskRepo;
        this.exitRequestRepo = exitRequestRepo;
        this.clearanceTaskRepo = clearanceTaskRepo;
        this.settlementRepo = settlementRepo;
        this.support = support;
    }

    @Transactional
    public int publishDraftShifts() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(7);
        int published = 0;
        for (ShiftAssignment assignment : shiftAssignmentRepo.findByStatus("DRAFT")) {
            LocalDate effectiveDate = assignment.getEffectiveDate();
            if (effectiveDate == null || effectiveDate.isBefore(today) || effectiveDate.isAfter(horizon)) continue;
            assignment.setStatus("ACTIVE");
            shiftAssignmentRepo.save(assignment);
            support.notifyEmployee(assignment.getEmployeeId(), "SCHEDULE", "Shift roster published",
                    "Your shift assignment effective " + effectiveDate + " has been published.", "/schedule");
            published++;
        }
        return published;
    }

    @Transactional(readOnly = true)
    public int trainingDueReminders() {
        LocalDate due = LocalDate.now().plusDays(3);
        int sent = 0;
        for (CourseAssignment assignment : courseAssignmentRepo.findAll()) {
            if (!assignment.isActive() || !due.equals(assignment.getDueDate())) continue;
            if (FINISHED_TRAINING.contains(SchedulerSupport.statusOf(assignment.getStatus()))) continue;
            support.notifyEmployee(assignment.getEmployeeId(), "TRAINING", "Training assignment due in 3 days",
                    "Course assignment #" + assignment.getId() + " is due on " + due + ".",
                    "/self/training");
            sent++;
        }
        return sent;
    }

    @Transactional(readOnly = true)
    public int escalateOnboardingTasks() {
        LocalDate today = LocalDate.now();
        Map<Long, Employee> employees = support.employeeMap();
        Set<Long> hrUsers = support.roleUserIds(HR_ROLES);
        int escalated = 0;
        for (OnboardingTask task : onboardingTaskRepo.findAll()) {
            if (!task.isActive() || task.getDueDate() == null || !task.getDueDate().isBefore(today)) continue;
            if (!PENDING_TASK_STATUSES.contains(SchedulerSupport.statusOf(task.getStatus()))) continue;
            Employee emp = employees.get(task.getEmployeeId());
            String employeeLabel = emp == null ? "Employee #" + task.getEmployeeId()
                    : emp.getFullName() + " (" + emp.getEmployeeCode() + ")";
            String message = "Onboarding task '" + task.getTaskName() + "' for " + employeeLabel
                    + " was due on " + task.getDueDate() + " and remains "
                    + task.getStatus() + ".";
            for (Long userId : hrUsers) {
                support.notifyUser(userId, "LIFECYCLE", "Overdue onboarding task escalation", message, "/lifecycle/onboarding");
            }
            escalated++;
        }
        return escalated;
    }

    @Transactional(readOnly = true)
    public int exitClearanceReminders() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(7);
        Map<Long, Employee> employees = support.employeeMap();
        int reminded = 0;
        for (ExitRequest exit : exitRequestRepo.findAll()) {
            LocalDate lwd = exit.getLastWorkingDate();
            if (lwd == null || lwd.isBefore(today) || lwd.isAfter(horizon)) continue;
            if (CLOSED_EXIT_STATUSES.contains(SchedulerSupport.statusOf(exit.getStatus()))) continue;
            Employee emp = employees.get(exit.getEmployeeId());
            String employeeLabel = emp == null ? "Employee #" + exit.getEmployeeId() : emp.getFullName();
            for (ClearanceTask task : clearanceTaskRepo.findByExitRequestIdOrderByIdAsc(exit.getId())) {
                if (!task.isActive() || !PENDING_TASK_STATUSES.contains(SchedulerSupport.statusOf(task.getStatus()))) continue;
                Set<Long> recipients = task.getAssigneeRole() != null && task.getAssigneeRole().startsWith("ROLE_")
                        ? support.roleUserIds(Set.of(task.getAssigneeRole()))
                        : support.roleUserIds(HR_ROLES);
                if (recipients.isEmpty()) recipients = support.roleUserIds(HR_ROLES);
                String message = "Clearance task '" + task.getTaskName() + "' for " + employeeLabel
                        + " (last working date " + lwd + ") is still " + task.getStatus() + ".";
                for (Long userId : recipients) {
                    support.notifyUser(userId, "EXIT", "Exit clearance reminder", message, "/exit/clearance");
                }
                reminded++;
            }
        }
        return reminded;
    }

    @Transactional
    public int prepareFinalSettlements() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(10);
        int created = 0;
        for (ExitRequest exit : exitRequestRepo.findAll()) {
            LocalDate lwd = exit.getLastWorkingDate();
            if (lwd == null || lwd.isBefore(today.minusDays(10)) || lwd.isAfter(horizon)) continue;
            if (CLOSED_EXIT_STATUSES.contains(SchedulerSupport.statusOf(exit.getStatus()))) continue;
            if (!settlementRepo.findByExitRequestId(exit.getId()).isEmpty()) continue;
            FinalSettlementInput input = new FinalSettlementInput();
            input.setExitRequestId(exit.getId());
            input.setPendingLeaveEncashment(BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP));
            input.setBonusAmount(BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP));
            input.setDeductions(BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP));
            input.setNetAmount(BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP));
            input.setStatus("DRAFT");
            input.setRemarks("Auto-prepared by scheduler for last working date " + lwd);
            settlementRepo.save(input);
            created++;
        }
        return created;
    }

    @Transactional(readOnly = true)
    public int milestoneNotifications() {
        LocalDate today = LocalDate.now();
        int sent = 0;
        for (Employee emp : support.activeEmployees()) {
            LocalDate dob = emp.getDateOfBirth();
            boolean birthday = dob != null && dob.getMonth() == today.getMonth() && dob.getDayOfMonth() == today.getDayOfMonth();
            LocalDate joining = emp.getJoiningDate();
            boolean anniversary = joining != null && joining.isBefore(today)
                    && joining.getMonth() == today.getMonth() && joining.getDayOfMonth() == today.getDayOfMonth();
            if (!birthday && !anniversary) continue;
            if (birthday) {
                support.notifyEmployee(emp.getId(), "ENGAGEMENT", "Happy Birthday!",
                        "Wishing you a wonderful birthday, " + emp.getFirstName() + ".", "/self/profile");
                sent++;
            }
            if (anniversary) {
                long years = ChronoUnit.YEARS.between(joining, today);
                support.notifyEmployee(emp.getId(), "ENGAGEMENT", "Work anniversary",
                        "Congratulations on completing " + years + " year(s) with the organization!", "/self/profile");
                sent++;
            }
        }
        return sent;
    }
}
