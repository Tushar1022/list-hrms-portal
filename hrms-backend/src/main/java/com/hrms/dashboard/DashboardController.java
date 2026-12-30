package com.hrms.dashboard;

import com.hrms.approval.ApprovalActionRepository;
import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.attendance.RegularizationRequestRepository;
import com.hrms.common.ApiResponse;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.notification.NotificationRepository;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.request.HRRequestRepository;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.RequirePermission;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import com.hrms.training.CourseAssignmentRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final EmployeeRepository employeeRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final RegularizationRequestRepository regularizationRequestRepository;
    private final HRRequestRepository hrRequestRepository;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final ApprovalActionRepository approvalActionRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;
    private final NotificationRepository notificationRepository;
    private final UserAccountRepository userAccountRepository;
    private final DataScopeHelper dataScopeHelper;

    public DashboardController(EmployeeRepository employeeRepository,
                               LeaveRequestRepository leaveRequestRepository,
                               LeaveBalanceRepository leaveBalanceRepository,
                               RegularizationRequestRepository regularizationRequestRepository,
                               HRRequestRepository hrRequestRepository,
                               ExpenseClaimRepository expenseClaimRepository,
                               ApprovalActionRepository approvalActionRepository,
                               AttendanceRecordRepository attendanceRecordRepository,
                               CourseAssignmentRepository courseAssignmentRepository,
                               NotificationRepository notificationRepository,
                               UserAccountRepository userAccountRepository,
                               DataScopeHelper dataScopeHelper) {
        this.employeeRepository = employeeRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.regularizationRequestRepository = regularizationRequestRepository;
        this.hrRequestRepository = hrRequestRepository;
        this.expenseClaimRepository = expenseClaimRepository;
        this.approvalActionRepository = approvalActionRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.courseAssignmentRepository = courseAssignmentRepository;
        this.notificationRepository = notificationRepository;
        this.userAccountRepository = userAccountRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @GetMapping("/summary")
    public ApiResponse<Map<String, Object>> summary() {
        Map<String, Object> out = new LinkedHashMap<>();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        out.put("employees", safe(() -> employeeRepository.count(), 0L));
        out.put("pendingLeaves", safe(() -> leaveRequestRepository.findByStatus("PENDING").size(), 0));
        out.put("pendingRegularizations", safe(() -> regularizationRequestRepository.findByStatus("PENDING").size(), 0));
        out.put("pendingRequests", safe(() -> hrRequestRepository.findByStatusInOrderByCreatedAtAsc(List.of("PENDING", "IN_PROGRESS")).size(), 0));
        out.put("pendingReimbursements", safe(() -> expenseClaimRepository.findByStatusInOrderByCreatedAtAsc(List.of("SUBMITTED", "PENDING", "MANAGER_APPROVED", "FINANCE_VERIFIED")).size(), 0));
        out.put("pendingApprovals", safe(() -> approvalActionRepository.findByDecisionOrderByIdDesc("PENDING").size(), 0));
        out.put("myLeaveBalance", safe(() -> myLeaveBalance(principal.getEmployeeId()), BigDecimal.ZERO));
        out.put("myAttendanceThisMonth", safe(() -> myAttendanceThisMonth(principal.getEmployeeId()), 0L));
        out.put("unreadNotifications", safe(() -> notificationRepository.countByUserIdAndReadFalseAndActiveTrue(principal.getId()), 0L));
        return ApiResponse.ok(out);
    }

    @GetMapping("/hr")
    @RequirePermission("DASHBOARD.VIEW.HR")
    public ApiResponse<Map<String, Object>> hr() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalEmployees", safe(() -> employeeRepository.count(), 0L));
        Map<String, Long> byStatus = new LinkedHashMap<>();
        safe(() -> employeeRepository.findAll(), List.<Employee>of()).forEach(e ->
                byStatus.merge(e.getEmploymentStatus() == null ? "UNKNOWN" : e.getEmploymentStatus(), 1L, Long::sum));
        out.put("employeesByStatus", byStatus);
        out.put("pendingLeaves", safe(() -> leaveRequestRepository.findByStatus("PENDING").size(), 0));
        out.put("pendingRequests", safe(() -> hrRequestRepository.findByStatusInOrderByCreatedAtAsc(List.of("PENDING", "IN_PROGRESS")).size(), 0));
        out.put("pendingRegularizations", safe(() -> regularizationRequestRepository.findByStatus("PENDING").size(), 0));
        out.put("trainedEmployees", safe(() -> courseAssignmentRepository.countByStatus("COMPLETED"), 0L));
        out.put("openApprovals", safe(() -> approvalActionRepository.findByDecisionOrderByIdDesc("PENDING").size(), 0));
        return ApiResponse.ok(out);
    }

    @GetMapping("/manager")
    @RequirePermission("DASHBOARD.VIEW.MANAGER")
    public ApiResponse<Map<String, Object>> manager() {
        Map<String, Object> out = new LinkedHashMap<>();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Set<Long> team = principal.getEmployeeId() == null
                ? Collections.emptySet() : safe(() -> dataScopeHelper.reportingLine(principal.getEmployeeId()), Collections.emptySet());
        out.put("teamSize", team.size());
        out.put("teamOnLeaveToday", safe(() -> leaveRequestRepository
                .findByEmployeeIdInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(team, LocalDate.now(), LocalDate.now()).size(), 0));
        out.put("pendingTeamLeaves", safe(() -> leaveRequestRepository.findByStatus("PENDING").stream()
                .filter(r -> team.contains(r.getEmployeeId())).count(), 0L));
        out.put("pendingTeamRegularizations", safe(() -> regularizationRequestRepository.findByStatus("PENDING").stream()
                .filter(r -> team.contains(r.getEmployeeId())).count(), 0L));
        out.put("pendingTeamRequests", safe(() -> hrRequestRepository.findByStatusInOrderByCreatedAtAsc(List.of("PENDING", "IN_PROGRESS")).stream()
                .filter(r -> team.contains(r.getEmployeeId())).count(), 0L));
        out.put("teamAttendanceToday", safe(() -> attendanceRecordRepository.findAll().stream()
                .filter(a -> team.contains(a.getEmployeeId()) && LocalDate.now().equals(a.getAttendanceDate())).count(), 0L));
        return ApiResponse.ok(out);
    }

    @GetMapping("/finance")
    @RequirePermission("DASHBOARD.VIEW.FINANCE")
    public ApiResponse<Map<String, Object>> finance() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pendingReimbursements", safe(() -> expenseClaimRepository.findByStatusInOrderByCreatedAtAsc(List.of("SUBMITTED", "PENDING", "MANAGER_APPROVED", "FINANCE_VERIFIED")).size(), 0));
        out.put("reimbursementAmountPending", safe(() -> expenseClaimRepository.findByStatusInOrderByCreatedAtAsc(List.of("SUBMITTED", "PENDING", "MANAGER_APPROVED", "FINANCE_VERIFIED")).stream()
                .map(c -> c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add), BigDecimal.ZERO));
        out.put("paidClaims", safe(() -> expenseClaimRepository.findAll().stream()
                .filter(c -> "PAID".equalsIgnoreCase(c.getStatus())).count(), 0L));
        return ApiResponse.ok(out);
    }

    @GetMapping("/training")
    @RequirePermission("DASHBOARD.VIEW.TRAINING")
    public ApiResponse<Map<String, Object>> training() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalAssignments", safe(() -> courseAssignmentRepository.count(), 0L));
        out.put("completedAssignments", safe(() -> courseAssignmentRepository.countByStatus("COMPLETED"), 0L));
        out.put("inProgressAssignments", safe(() -> courseAssignmentRepository.countByStatus("IN_PROGRESS"), 0L));
        out.put("overdueAssignments", safe(() -> courseAssignmentRepository.findAll().stream()
                .filter(a -> "OVERDUE".equalsIgnoreCase(a.getStatus())).count(), 0L));
        return ApiResponse.ok(out);
    }

    private BigDecimal myLeaveBalance(Long employeeId) {
        if (employeeId == null) return BigDecimal.ZERO;
        int year = LocalDate.now().getYear();
        return leaveBalanceRepository.findAll().stream()
                .filter(b -> b.getYear() == year && employeeId.equals(b.getEmployeeId()))
                .map(this::available)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal available(LeaveBalance b) {
        BigDecimal total = nvl(b.getEntitlement()).add(nvl(b.getAccrued()))
                .add(nvl(b.getCarriedForward())).add(nvl(b.getAdjusted()));
        return total.subtract(nvl(b.getUsed())).subtract(nvl(b.getPending()));
    }

    private BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private long myAttendanceThisMonth(Long employeeId) {
        if (employeeId == null) return 0L;
        LocalDate start = LocalDate.now().withDayOfMonth(1);
        LocalDate end = LocalDate.now();
        return attendanceRecordRepository.findAll().stream()
                .filter(a -> employeeId.equals(a.getEmployeeId())
                        && a.getAttendanceDate() != null
                        && !a.getAttendanceDate().isBefore(start)
                        && !a.getAttendanceDate().isAfter(end))
                .count();
    }

    private <T> T safe(java.util.function.Supplier<T> supplier, T fallback) {
        try {
            T value = supplier.get();
            return value == null ? fallback : value;
        } catch (Exception ex) {
            return fallback;
        }
    }
}
