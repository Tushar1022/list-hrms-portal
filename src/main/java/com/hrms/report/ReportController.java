package com.hrms.report;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.common.ApiResponse;
import com.hrms.common.CsvExporter;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.organization.Department;
import com.hrms.organization.DepartmentRepository;
import com.hrms.organization.Location;
import com.hrms.organization.LocationRepository;
import com.hrms.payroll.Payslip;
import com.hrms.payroll.PayslipRepository;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.reward.Recognition;
import com.hrms.reward.RecognitionRepository;
import com.hrms.reward.RewardRecord;
import com.hrms.reward.RewardRecordRepository;
import com.hrms.security.RequirePermission;
import com.hrms.training.CompletionRecord;
import com.hrms.training.CompletionRecordRepository;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.training.CourseRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final LocationRepository locationRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final PayslipRepository payslipRepository;
    private final CourseRepository courseRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;
    private final CompletionRecordRepository completionRecordRepository;
    private final RecognitionRepository recognitionRepository;
    private final RewardRecordRepository rewardRecordRepository;

    public ReportController(EmployeeRepository employeeRepository,
                            DepartmentRepository departmentRepository,
                            LocationRepository locationRepository,
                            AttendanceRecordRepository attendanceRecordRepository,
                            LeaveRequestRepository leaveRequestRepository,
                            ExpenseClaimRepository expenseClaimRepository,
                            PayslipRepository payslipRepository,
                            CourseRepository courseRepository,
                            CourseAssignmentRepository courseAssignmentRepository,
                            CompletionRecordRepository completionRecordRepository,
                            RecognitionRepository recognitionRepository,
                            RewardRecordRepository rewardRecordRepository) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.locationRepository = locationRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.expenseClaimRepository = expenseClaimRepository;
        this.payslipRepository = payslipRepository;
        this.courseRepository = courseRepository;
        this.courseAssignmentRepository = courseAssignmentRepository;
        this.completionRecordRepository = completionRecordRepository;
        this.recognitionRepository = recognitionRepository;
        this.rewardRecordRepository = rewardRecordRepository;
    }

    @GetMapping("/headcount")
    @RequirePermission("REPORT.HEADCOUNT.VIEW")
    public ApiResponse<Map<String, Object>> headcount() {
        List<Employee> employees = employeeRepository.findAll();
        Map<Long, String> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));
        Map<Long, String> locations = locationRepository.findAll().stream()
                .collect(Collectors.toMap(Location::getId, Location::getName, (a, b) -> a));
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, Long> byDepartment = new LinkedHashMap<>();
        Map<String, Long> byLocation = new LinkedHashMap<>();
        for (Employee e : employees) {
            byStatus.merge(e.getEmploymentStatus() == null ? "UNKNOWN" : e.getEmploymentStatus(), 1L, Long::sum);
            byDepartment.merge(e.getDepartmentId() == null ? "UNASSIGNED"
                    : departments.getOrDefault(e.getDepartmentId(), "Dept #" + e.getDepartmentId()), 1L, Long::sum);
            byLocation.merge(e.getLocationId() == null ? "UNASSIGNED"
                    : locations.getOrDefault(e.getLocationId(), "Loc #" + e.getLocationId()), 1L, Long::sum);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", employees.size());
        out.put("byStatus", byStatus);
        out.put("byDepartment", byDepartment);
        out.put("byLocation", byLocation);
        out.put("rows", headcountRows(employees, departments, locations));
        return ApiResponse.ok(out);
    }

    @GetMapping("/headcount/export")
    @RequirePermission("REPORT.HEADCOUNT.VIEW")
    public ResponseEntity<byte[]> exportHeadcount() {
        List<Employee> employees = employeeRepository.findAll();
        Map<Long, String> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));
        Map<Long, String> locations = locationRepository.findAll().stream()
                .collect(Collectors.toMap(Location::getId, Location::getName, (a, b) -> a));
        return csv("headcount-report.csv", headcountRows(employees, departments, locations),
                col("Employee Code", "employeeCode"), col("Employee Name", "employeeName"),
                col("Status", "status"), col("Department", "department"), col("Location", "location"));
    }

    @GetMapping("/attendance")
    @RequirePermission("REPORT.ATTENDANCE.VIEW")
    public ApiResponse<Map<String, Object>> attendance(@RequestParam(required = false) LocalDate from,
                                                       @RequestParam(required = false) LocalDate to) {
        List<AttendanceRecord> records = filtered(attendanceRecordRepository.findAll(), AttendanceRecord::getAttendanceDate, from, to);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<Long, Long> byEmployee = new LinkedHashMap<>();
        int totalLateMinutes = 0;
        for (AttendanceRecord r : records) {
            byStatus.merge(r.getStatus(), 1L, Long::sum);
            byEmployee.merge(r.getEmployeeId(), 1L, Long::sum);
            totalLateMinutes += r.getLateMinutes();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRecords", records.size());
        out.put("byStatus", byStatus);
        out.put("byEmployee", byEmployee);
        out.put("totalLateMinutes", totalLateMinutes);
        out.put("rows", attendanceRows(records));
        return ApiResponse.ok(out);
    }

    @GetMapping("/attendance/export")
    @RequirePermission("REPORT.ATTENDANCE.VIEW")
    public ResponseEntity<byte[]> exportAttendance(@RequestParam(required = false) LocalDate from,
                                                   @RequestParam(required = false) LocalDate to) {
        List<AttendanceRecord> records = filtered(attendanceRecordRepository.findAll(), AttendanceRecord::getAttendanceDate, from, to);
        return csv("attendance-report.csv", attendanceRows(records),
                col("Employee ID", "employeeId"), col("Date", "date"), col("Status", "status"),
                col("Work Hours", "workHours"), col("Late Minutes", "lateMinutes"));
    }

    @GetMapping("/leave")
    @RequirePermission("REPORT.LEAVE.VIEW")
    public ApiResponse<Map<String, Object>> leave(@RequestParam(required = false) LocalDate from,
                                                  @RequestParam(required = false) LocalDate to) {
        List<LeaveRequest> requests = filtered(leaveRequestRepository.findAll(), LeaveRequest::getStartDate, from, to);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (LeaveRequest r : requests) byStatus.merge(r.getStatus(), 1L, Long::sum);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRequests", requests.size());
        out.put("byStatus", byStatus);
        out.put("totalDays", requests.stream().map(r -> r.getDays() == null ? BigDecimal.ZERO : r.getDays())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        out.put("rows", leaveRows(requests));
        return ApiResponse.ok(out);
    }

    @GetMapping("/leave/export")
    @RequirePermission("REPORT.LEAVE.VIEW")
    public ResponseEntity<byte[]> exportLeave(@RequestParam(required = false) LocalDate from,
                                              @RequestParam(required = false) LocalDate to) {
        return csv("leave-report.csv", leaveRows(filtered(leaveRequestRepository.findAll(), LeaveRequest::getStartDate, from, to)),
                col("Employee ID", "employeeId"), col("Start Date", "startDate"), col("End Date", "endDate"),
                col("Days", "days"), col("Status", "status"));
    }

    @GetMapping("/reimbursement")
    @RequirePermission("REPORT.REIMBURSEMENT.VIEW")
    public ApiResponse<Map<String, Object>> reimbursement(@RequestParam(required = false) LocalDate from,
                                                          @RequestParam(required = false) LocalDate to) {
        List<ExpenseClaim> claims = filtered(expenseClaimRepository.findAll(), ExpenseClaim::getClaimDate, from, to);
        Map<String, Long> countByStatus = new LinkedHashMap<>();
        Map<String, BigDecimal> amountByStatus = new LinkedHashMap<>();
        for (ExpenseClaim c : claims) {
            String status = c.getStatus() == null ? "UNKNOWN" : c.getStatus();
            countByStatus.merge(status, 1L, Long::sum);
            amountByStatus.merge(status, c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount(), BigDecimal::add);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalClaims", claims.size());
        out.put("totalAmount", claims.stream().map(c -> c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        out.put("countByStatus", countByStatus);
        out.put("amountByStatus", amountByStatus);
        out.put("rows", reimbursementRows(claims));
        return ApiResponse.ok(out);
    }

    @GetMapping("/reimbursement/export")
    @RequirePermission("REPORT.REIMBURSEMENT.VIEW")
    public ResponseEntity<byte[]> exportReimbursement(@RequestParam(required = false) LocalDate from,
                                                      @RequestParam(required = false) LocalDate to) {
        return csv("reimbursement-report.csv", reimbursementRows(filtered(expenseClaimRepository.findAll(), ExpenseClaim::getClaimDate, from, to)),
                col("Claim Number", "claimNumber"), col("Employee ID", "employeeId"), col("Title", "title"),
                col("Amount", "amount"), col("Status", "status"));
    }

    @GetMapping("/payroll")
    @RequirePermission(value = "REPORT.PAYROLL.VIEW", sensitive = true, sensitiveEntity = "PAYSLIP")
    public ApiResponse<Map<String, Object>> payroll(@RequestParam(required = false) Integer year,
                                                    @RequestParam(required = false) Integer month) {
        List<Payslip> slips = payslipRepository.findAll().stream()
                .filter(p -> year == null || p.getPeriodYear() == year)
                .filter(p -> month == null || p.getPeriodMonth() == month)
                .toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalPayslips", slips.size());
        out.put("totalGross", sum(slips, Payslip::getGrossAmount));
        out.put("totalEarnings", sum(slips, Payslip::getEarnings));
        out.put("totalDeductions", sum(slips, Payslip::getDeductions));
        out.put("totalNet", sum(slips, Payslip::getNetAmount));
        out.put("rows", payrollRows(slips));
        return ApiResponse.ok(out);
    }

    @GetMapping("/payroll/export")
    @RequirePermission(value = "REPORT.PAYROLL.VIEW", sensitive = true, sensitiveEntity = "PAYSLIP")
    public ResponseEntity<byte[]> exportPayroll(@RequestParam(required = false) Integer year,
                                                @RequestParam(required = false) Integer month) {
        List<Payslip> slips = payslipRepository.findAll().stream()
                .filter(p -> year == null || p.getPeriodYear() == year)
                .filter(p -> month == null || p.getPeriodMonth() == month)
                .toList();
        return csv("payroll-report.csv", payrollRows(slips),
                col("Employee ID", "employeeId"), col("Year", "year"), col("Month", "month"),
                col("Gross", "gross"), col("Earnings", "earnings"), col("Deductions", "deductions"), col("Net", "net"));
    }

    @GetMapping("/training")
    @RequirePermission("REPORT.TRAINING.VIEW")
    public ApiResponse<Map<String, Object>> training() {
        List<Course> courses = courseRepository.findAll();
        List<CourseAssignment> assignments = courseAssignmentRepository.findAll();
        List<CompletionRecord> completions = completionRecordRepository.findAll();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCourses", courses.size());
        out.put("totalAssignments", assignments.size());
        out.put("completedAssignments", assignments.stream().filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus())).count());
        out.put("totalCompletions", completions.size());
        out.put("rows", trainingRows(courses, assignments, completions));
        return ApiResponse.ok(out);
    }

    @GetMapping("/training/export")
    @RequirePermission("REPORT.TRAINING.VIEW")
    public ResponseEntity<byte[]> exportTraining() {
        return csv("training-report.csv", trainingRows(courseRepository.findAll(),
                        courseAssignmentRepository.findAll(), completionRecordRepository.findAll()),
                col("Course Code", "courseCode"), col("Course Title", "courseTitle"),
                col("Assignments", "assignments"), col("Completions", "completions"));
    }

    @GetMapping("/recognition")
    @RequirePermission("REPORT.RECOGNITION.VIEW")
    public ApiResponse<Map<String, Object>> recognition() {
        List<Recognition> recognitions = recognitionRepository.findAll();
        List<RewardRecord> rewards = rewardRecordRepository.findAll();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRecognitions", recognitions.size());
        out.put("publishedRecognitions", recognitions.stream()
                .filter(r -> "PUBLISHED".equalsIgnoreCase(r.getStatus()) || "APPROVED".equalsIgnoreCase(r.getStatus())).count());
        out.put("totalRewards", rewards.size());
        out.put("totalPoints", rewards.stream().mapToInt(r -> r.getPoints()).sum());
        out.put("rows", recognitionRows(recognitions, rewards));
        return ApiResponse.ok(out);
    }

    @GetMapping("/recognition/export")
    @RequirePermission("REPORT.RECOGNITION.VIEW")
    public ResponseEntity<byte[]> exportRecognition() {
        return csv("recognition-report.csv", recognitionRows(recognitionRepository.findAll(), rewardRecordRepository.findAll()),
                col("Employee ID", "employeeId"), col("Recognition ID", "recognitionId"),
                col("Award Type", "awardType"), col("Points", "points"));
    }

    private <T> List<T> filtered(List<T> source, Function<T, LocalDate> dateGetter, LocalDate from, LocalDate to) {
        return source.stream()
                .filter(r -> {
                    LocalDate d = dateGetter.apply(r);
                    return (from == null || d == null || !d.isBefore(from))
                            && (to == null || d == null || !d.isAfter(to));
                }).toList();
    }

    private BigDecimal sum(List<Payslip> slips, Function<Payslip, BigDecimal> getter) {
        return slips.stream().map(getter).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Map<String, Object>> headcountRows(List<Employee> employees,
                                                    Map<Long, String> departments, Map<Long, String> locations) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Employee e : employees) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeCode", e.getEmployeeCode());
            row.put("employeeName", e.getFullName());
            row.put("status", e.getEmploymentStatus());
            row.put("department", e.getDepartmentId() == null ? "UNASSIGNED"
                    : departments.getOrDefault(e.getDepartmentId(), "Dept #" + e.getDepartmentId()));
            row.put("location", e.getLocationId() == null ? "UNASSIGNED"
                    : locations.getOrDefault(e.getLocationId(), "Loc #" + e.getLocationId()));
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> attendanceRows(List<AttendanceRecord> records) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AttendanceRecord r : records) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", r.getEmployeeId());
            row.put("date", r.getAttendanceDate());
            row.put("status", r.getStatus());
            row.put("workHours", r.getWorkHours());
            row.put("lateMinutes", r.getLateMinutes());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> leaveRows(List<LeaveRequest> requests) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (LeaveRequest r : requests) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", r.getEmployeeId());
            row.put("startDate", r.getStartDate());
            row.put("endDate", r.getEndDate());
            row.put("days", r.getDays());
            row.put("status", r.getStatus());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> reimbursementRows(List<ExpenseClaim> claims) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ExpenseClaim c : claims) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("claimNumber", c.getClaimNumber());
            row.put("employeeId", c.getEmployeeId());
            row.put("title", c.getTitle());
            row.put("amount", c.getTotalAmount());
            row.put("status", c.getStatus());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> payrollRows(List<Payslip> slips) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Payslip p : slips) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", p.getEmployeeId());
            row.put("year", p.getPeriodYear());
            row.put("month", p.getPeriodMonth());
            row.put("gross", p.getGrossAmount());
            row.put("earnings", p.getEarnings());
            row.put("deductions", p.getDeductions());
            row.put("net", p.getNetAmount());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> trainingRows(List<Course> courses,
                                                   List<CourseAssignment> assignments,
                                                   List<CompletionRecord> completions) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Course c : courses) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("courseCode", c.getCode());
            row.put("courseTitle", c.getTitle());
            row.put("assignments", assignments.stream().filter(a -> a.getCourseId().equals(c.getId())).count());
            row.put("completions", completions.stream().filter(r -> r.getCourseId().equals(c.getId())).count());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> recognitionRows(List<Recognition> recognitions,
                                                      List<RewardRecord> rewards) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (RewardRecord r : rewards) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", r.getEmployeeId());
            row.put("recognitionId", r.getRecognitionId());
            row.put("awardType", r.getAwardType());
            row.put("points", r.getPoints());
            rows.add(row);
        }
        for (Recognition r : recognitions) {
            if (r.getStatus() == null || !Set.of("APPROVED", "PUBLISHED").contains(r.getStatus().toUpperCase(Locale.ROOT))) continue;
            boolean recorded = rewards.stream().anyMatch(x -> Objects.equals(x.getRecognitionId(), r.getId()));
            if (recorded) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", r.getNomineeEmployeeId());
            row.put("recognitionId", r.getId());
            row.put("awardType", r.getStatus());
            row.put("points", 0);
            rows.add(row);
        }
        return rows;
    }

    @SafeVarargs
    private static ResponseEntity<byte[]> csv(String filename, List<Map<String, Object>> rows,
                                              Map.Entry<String, Function<Object, Object>>... columns) {
        return CsvExporter.csv(filename, rows, columns);
    }

    private static Map.Entry<String, Function<Object, Object>> col(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }
}
