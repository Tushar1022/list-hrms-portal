package com.hrms.studio;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.audit.AuditLog;
import com.hrms.audit.AuditLogRepository;
import com.hrms.audit.SensitiveAccessLogRepository;
import com.hrms.document.LetterTemplate;
import com.hrms.document.LetterTemplateRepository;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.exitmanagement.ClearanceTask;
import com.hrms.exitmanagement.ClearanceTaskRepository;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.exitmanagement.ExitRequestRepository;
import com.hrms.lifecycle.OnboardingTask;
import com.hrms.lifecycle.OnboardingTaskRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.organization.*;
import com.hrms.payroll.*;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.request.HRRequest;
import com.hrms.request.HRRequestRepository;
import com.hrms.schedule.Shift;
import com.hrms.schedule.ShiftAssignment;
import com.hrms.schedule.ShiftAssignmentRepository;
import com.hrms.schedule.ShiftRepository;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.training.CourseRepository;
import com.hrms.util.DateTimeUtil;
import com.hrms.util.MaskingUtil;
import com.hrms.util.StringFormatUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.*;

@Component
public class StudioDataResolver {

    private final OrganizationProfileRepository orgRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final DesignationRepository designationRepo;
    private final LocationRepository locationRepo;
    private final PayslipRepository payslipRepo;
    private final PayrollLineRepository payrollLineRepo;
    private final PayrollRunRepository payrollRunRepo;
    private final EmployeeSalaryRepository employeeSalaryRepo;
    private final LeaveBalanceRepository leaveBalanceRepo;
    private final LeaveTypeRepository leaveTypeRepo;
    private final AttendanceRecordRepository attendanceRecordRepo;
    private final HolidayRepository holidayRepo;
    private final CourseAssignmentRepository courseAssignmentRepo;
    private final CourseRepository courseRepo;
    private final ExitRequestRepository exitRequestRepo;
    private final ClearanceTaskRepository clearanceTaskRepo;
    private final OnboardingTaskRepository onboardingTaskRepo;
    private final ExpenseClaimRepository expenseClaimRepo;
    private final HRRequestRepository hrRequestRepo;
    private final ShiftAssignmentRepository shiftAssignmentRepo;
    private final ShiftRepository shiftRepo;
    private final AuditLogRepository auditLogRepo;
    private final SensitiveAccessLogRepository sensitiveAccessLogRepo;
    private final StudioDocumentTemplateRepository templateRepo;
    private final LetterTemplateRepository letterTemplateRepo;

    public StudioDataResolver(OrganizationProfileRepository orgRepo,
                              EmployeeRepository employeeRepo,
                              DepartmentRepository departmentRepo,
                              DesignationRepository designationRepo,
                              LocationRepository locationRepo,
                              PayslipRepository payslipRepo,
                              PayrollLineRepository payrollLineRepo,
                              PayrollRunRepository payrollRunRepo,
                              EmployeeSalaryRepository employeeSalaryRepo,
                              LeaveBalanceRepository leaveBalanceRepo,
                              LeaveTypeRepository leaveTypeRepo,
                              AttendanceRecordRepository attendanceRecordRepo,
                              HolidayRepository holidayRepo,
                              CourseAssignmentRepository courseAssignmentRepo,
                              CourseRepository courseRepo,
                              ExitRequestRepository exitRequestRepo,
                              ClearanceTaskRepository clearanceTaskRepo,
                              OnboardingTaskRepository onboardingTaskRepo,
                              ExpenseClaimRepository expenseClaimRepo,
                              HRRequestRepository hrRequestRepo,
                              ShiftAssignmentRepository shiftAssignmentRepo,
                              ShiftRepository shiftRepo,
                              AuditLogRepository auditLogRepo,
                              SensitiveAccessLogRepository sensitiveAccessLogRepo,
                              StudioDocumentTemplateRepository templateRepo,
                              LetterTemplateRepository letterTemplateRepo) {
        this.orgRepo = orgRepo;
        this.employeeRepo = employeeRepo;
        this.departmentRepo = departmentRepo;
        this.designationRepo = designationRepo;
        this.locationRepo = locationRepo;
        this.payslipRepo = payslipRepo;
        this.payrollLineRepo = payrollLineRepo;
        this.payrollRunRepo = payrollRunRepo;
        this.employeeSalaryRepo = employeeSalaryRepo;
        this.leaveBalanceRepo = leaveBalanceRepo;
        this.leaveTypeRepo = leaveTypeRepo;
        this.attendanceRecordRepo = attendanceRecordRepo;
        this.holidayRepo = holidayRepo;
        this.courseAssignmentRepo = courseAssignmentRepo;
        this.courseRepo = courseRepo;
        this.exitRequestRepo = exitRequestRepo;
        this.clearanceTaskRepo = clearanceTaskRepo;
        this.onboardingTaskRepo = onboardingTaskRepo;
        this.expenseClaimRepo = expenseClaimRepo;
        this.hrRequestRepo = hrRequestRepo;
        this.shiftAssignmentRepo = shiftAssignmentRepo;
        this.shiftRepo = shiftRepo;
        this.auditLogRepo = auditLogRepo;
        this.sensitiveAccessLogRepo = sensitiveAccessLogRepo;
        this.templateRepo = templateRepo;
        this.letterTemplateRepo = letterTemplateRepo;
    }

    public OrganizationProfile organization() {
        return orgRepo.findAll().stream().findFirst().orElse(null);
    }

    public String orgName() {
        OrganizationProfile org = organization();
        return org != null && org.getName() != null ? org.getName() : "Organization HRMS Portal";
    }

    public String orgAddress() {
        OrganizationProfile org = organization();
        if (org == null) return "Human Resources Department";
        return joinNonBlank(", ", org.getAddress(), org.getCity(), org.getState(), org.getPincode());
    }

    public Optional<Employee> employee(Long id) {
        return id == null ? Optional.empty() : employeeRepo.findById(id);
    }

    public List<Employee> allEmployees() {
        return employeeRepo.findAll();
    }

    public String deptName(Long id) {
        if (id == null) return "—";
        return departmentRepo.findById(id).map(Department::getName).orElse("#" + id);
    }

    public String desigName(Long id) {
        if (id == null) return "—";
        return designationRepo.findById(id).map(Designation::getName).orElse("#" + id);
    }

    public String locName(Long id) {
        if (id == null) return "—";
        return locationRepo.findById(id).map(Location::getName).orElse("#" + id);
    }

    public String managerName(Employee employee) {
        if (employee == null || employee.getReportingManagerId() == null) return "—";
        return employeeRepo.findById(employee.getReportingManagerId())
                .map(Employee::getFullName).orElse("#" + employee.getReportingManagerId());
    }

    public Map<String, String> employeeVars(Employee emp) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("employeeName", emp == null ? "Employee" : safe(emp.getFullName()));
        vars.put("fullName", emp == null ? "Employee" : safe(emp.getFullName()));
        vars.put("firstName", emp == null ? "" : safe(emp.getFirstName()));
        vars.put("employeeCode", emp == null ? "—" : safe(emp.getEmployeeCode()));
        vars.put("department", emp == null ? "—" : deptName(emp.getDepartmentId()));
        vars.put("designation", emp == null ? "—" : desigName(emp.getDesignationId()));
        vars.put("location", emp == null ? "—" : locName(emp.getLocationId()));
        vars.put("workEmail", emp == null ? "—" : safe(emp.getWorkEmail()));
        vars.put("mobile", emp == null ? "—" : safe(emp.getMobile()));
        vars.put("joiningDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()));
        vars.put("confirmationDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getConfirmationDate()));
        vars.put("employmentType", emp == null ? "—" : safe(emp.getEmploymentType()));
        vars.put("employmentStatus", emp == null ? "—" : safe(emp.getEmploymentStatus()));
        vars.put("reportingManager", emp == null ? "—" : managerName(emp));
        vars.put("organizationName", orgName());
        vars.put("organizationAddress", orgAddress());
        vars.put("date", DateTimeUtil.formatDate(LocalDate.now()));
        return vars;
    }

    public String interpolatedBody(DocumentType type, Employee emp, Map<String, String> overrides) {
        StudioDocumentTemplate studioTemplate = templateRepo.findByDocumentTypeAndActiveTrue(type)
                .stream().findFirst().orElse(null);
        String body = null;
        String header = null;
        String footer = null;
        if (studioTemplate != null) {
            body = studioTemplate.getBodyTemplate();
            header = studioTemplate.getHeaderText();
            footer = studioTemplate.getFooterText();
        } else {
            body = letterTemplateRepo.findAll().stream()
                    .filter(t -> t.getCode() != null && t.getCode().equalsIgnoreCase(type.name()))
                    .map(LetterTemplate::getBodyTemplate)
                    .findFirst().orElse(null);
        }
        if (body == null || body.isBlank()) return null;
        Map<String, String> vars = new LinkedHashMap<>(employeeVars(emp));
        if (header != null) vars.put("headerText", header);
        if (footer != null) vars.put("footerText", footer);
        if (overrides != null) vars.putAll(overrides);
        return StringFormatUtil.interpolate(body, vars);
    }

    public StudioDocumentTemplate activeTemplate(DocumentType type) {
        return templateRepo.findByDocumentTypeAndActiveTrue(type).stream().findFirst().orElse(null);
    }

    public Payslip latestPayslip(Long employeeId) {
        if (employeeId == null) return null;
        return payslipRepo.findByEmployeeIdOrderByPeriodYearDescPeriodMonthDesc(employeeId)
                .stream().findFirst().orElse(null);
    }

    public List<Payslip> payslips(Long employeeId) {
        return employeeId == null ? List.of()
                : payslipRepo.findByEmployeeIdOrderByPeriodYearDescPeriodMonthDesc(employeeId);
    }

    public PayrollLine payrollLine(Long id) {
        return id == null ? null : payrollLineRepo.findById(id).orElse(null);
    }

    public PayrollRun payrollRun(Long id) {
        return id == null ? null : payrollRunRepo.findById(id).orElse(null);
    }

    public List<Payslip> payslipsByRun(Long runId) {
        return runId == null ? List.of() : payslipRepo.findByRunIdOrderByEmployeeIdAsc(runId);
    }

    public List<Payslip> allPayslips() {
        return payslipRepo.findAll();
    }

    public EmployeeSalary activeSalary(Long employeeId) {
        if (employeeId == null) return null;
        return employeeSalaryRepo.findByEmployeeIdOrderByEffectiveFromDesc(employeeId)
                .stream().findFirst().orElse(null);
    }

    public List<LeaveBalance> leaveBalances(Long employeeId, int year) {
        return employeeId == null ? List.of() : leaveBalanceRepo.findByEmployeeIdAndYear(employeeId, year);
    }

    public List<LeaveBalance> leaveBalancesByYear(int year) {
        return leaveBalanceRepo.findByYear(year);
    }

    public LeaveType leaveType(Long id) {
        return id == null ? null : leaveTypeRepo.findById(id).orElse(null);
    }

    public Map<Long, LeaveType> leaveTypesById() {
        Map<Long, LeaveType> map = new LinkedHashMap<>();
        leaveTypeRepo.findAll().forEach(t -> map.put(t.getId(), t));
        return map;
    }

    public List<AttendanceRecord> attendance(Long employeeId, LocalDate from, LocalDate to) {
        if (employeeId == null) return List.of();
        return attendanceRecordRepo.findByEmployeeIdAndAttendanceDateBetween(employeeId, from, to);
    }

    public List<Holiday> holidays() {
        return holidayRepo.findAll();
    }

    public List<CourseAssignment> courseAssignments(Long employeeId) {
        return employeeId == null ? List.of() : courseAssignmentRepo.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    public Course course(Long id) {
        return id == null ? null : courseRepo.findById(id).orElse(null);
    }

    public ExitRequest latestExitRequest(Long employeeId) {
        if (employeeId == null) return null;
        return exitRequestRepo.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream().findFirst().orElse(null);
    }

    public List<ExitRequest> exitRequests() {
        return exitRequestRepo.findAll();
    }

    public List<ClearanceTask> clearanceTasks(Long exitRequestId) {
        return exitRequestId == null ? List.of() : clearanceTaskRepo.findByExitRequestIdOrderByIdAsc(exitRequestId);
    }

    public List<OnboardingTask> onboardingTasks(Long employeeId) {
        return employeeId == null ? List.of() : onboardingTaskRepo.findByEmployeeIdOrderByDueDateAscIdAsc(employeeId);
    }

    public List<ExpenseClaim> expenseClaims(Long employeeId) {
        return employeeId == null ? List.of() : expenseClaimRepo.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    public List<ExpenseClaim> expenseClaims() {
        return expenseClaimRepo.findAll();
    }

    public List<HRRequest> hrRequests(Long employeeId) {
        return employeeId == null ? List.of() : hrRequestRepo.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    public ShiftAssignment shiftAssignment(Long employeeId) {
        if (employeeId == null) return null;
        return shiftAssignmentRepo.findFirstByEmployeeIdAndStatusOrderByEffectiveDateDescIdDesc(employeeId, "ACTIVE")
                .orElseGet(() -> shiftAssignmentRepo.findByEmployeeId(employeeId).stream().findFirst().orElse(null));
    }

    public List<ShiftAssignment> shiftAssignments() {
        return shiftAssignmentRepo.findAll();
    }

    public Shift shift(Long id) {
        return id == null ? null : shiftRepo.findById(id).orElse(null);
    }

    public List<AuditLog> recentAuditLogs(int limit) {
        return auditLogRepo.findAll(org.springframework.data.domain.PageRequest
                .of(0, Math.max(1, Math.min(200, limit)),
                        org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")))
                .getContent();
    }

    public long sensitiveAccessCount() {
        return sensitiveAccessLogRepo.count();
    }

    public String maskPan(String pan) {
        return MaskingUtil.maskPan(pan);
    }

    public String maskAadhaar(String aadhaar) {
        return MaskingUtil.maskAadhaar(aadhaar);
    }

    public String maskBankAccount(String account) {
        return MaskingUtil.maskBankAccount(account);
    }

    public static String safe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    public static String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    public static String money(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount;
        return "INR " + indianNumber(safe.setScale(2, RoundingMode.HALF_UP));
    }

    public static String indianNumber(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP);
        String plain = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US))
                .format(safe.abs());
        int dot = plain.indexOf('.');
        String intPart = dot >= 0 ? plain.substring(0, dot) : plain;
        String decPart = dot >= 0 ? plain.substring(dot) : ".00";
        if (intPart.length() <= 3) return (safe.signum() < 0 ? "-" : "") + intPart + decPart;
        String lastThree = intPart.substring(intPart.length() - 3);
        String rest = intPart.substring(0, intPart.length() - 3);
        StringBuilder grouped = new StringBuilder();
        int count = 0;
        for (int i = rest.length() - 1; i >= 0; i--) {
            grouped.insert(0, rest.charAt(i));
            if (++count == 2 && i > 0) {
                grouped.insert(0, ',');
                count = 0;
            }
        }
        return (safe.signum() < 0 ? "-" : "") + grouped + "," + lastThree + decPart;
    }

    public static String joinNonBlank(String separator, String... parts) {
        StringJoiner joiner = new StringJoiner(separator);
        if (parts != null) {
            for (String part : parts) {
                if (part != null && !part.isBlank()) joiner.add(part.trim());
            }
        }
        return joiner.toString();
    }
}
