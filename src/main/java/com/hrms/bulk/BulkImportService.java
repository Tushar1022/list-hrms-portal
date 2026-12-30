package com.hrms.bulk;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeContact;
import com.hrms.employee.EmployeeContactRepository;
import com.hrms.employee.EmployeeRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.organization.*;
import com.hrms.payroll.Payslip;
import com.hrms.payroll.PayslipRepository;
import com.hrms.reimbursement.ExpenseCategory;
import com.hrms.reimbursement.ExpenseCategoryRepository;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.training.CourseRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BulkImportService {

    public static final List<String> IMPORT_HEADERS = List.of(
            "employeeCode", "firstName", "lastName", "workEmail", "mobile", "joiningDate",
            "departmentCode", "designationCode", "locationCode", "employmentType", "reportingManagerCode");

    private static final Map<String, String> HEADER_ALIASES = new HashMap<>();
    private static final DateTimeFormatter STRICT_ISO_DATE = new DateTimeFormatterBuilder()
            .appendPattern("uuuu-MM-dd").toFormatter().withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_IMPORT_ROWS = 10000;
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    static {
        for (String header : IMPORT_HEADERS) HEADER_ALIASES.put(normalizeHeader(header), header);
        HEADER_ALIASES.put("mobilenumber", "mobile");
    }

    private record CsvRecord(int lineNumber, List<String> cells) {
    }

    private record RowCandidate(Employee employee, String mobile) {
    }

    private record RowResult(RowCandidate candidate, String field, String message) {
        static RowResult ok(RowCandidate candidate) {
            return new RowResult(candidate, null, null);
        }

        static RowResult error(String field, String message) {
            return new RowResult(null, field, message);
        }
    }

    private record ExportTable(String filenameBase, List<String> headers, List<List<Object>> rows) {
    }

    private final EmployeeRepository employeeRepository;
    private final EmployeeContactRepository employeeContactRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final LocationRepository locationRepository;
    private final EmploymentTypeRepository employmentTypeRepository;
    private final HolidayRepository holidayRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final ExpenseCategoryRepository expenseCategoryRepository;
    private final PayslipRepository payslipRepository;
    private final CourseRepository courseRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;
    private final DataScopeHelper dataScopeHelper;
    private final AuditService auditService;
    private final PlatformTransactionManager transactionManager;

    public BulkImportService(EmployeeRepository employeeRepository,
                             EmployeeContactRepository employeeContactRepository,
                             DepartmentRepository departmentRepository,
                             DesignationRepository designationRepository,
                             LocationRepository locationRepository,
                             EmploymentTypeRepository employmentTypeRepository,
                             HolidayRepository holidayRepository,
                             LeaveRequestRepository leaveRequestRepository,
                             LeaveBalanceRepository leaveBalanceRepository,
                             LeaveTypeRepository leaveTypeRepository,
                             AttendanceRecordRepository attendanceRecordRepository,
                             ExpenseClaimRepository expenseClaimRepository,
                             ExpenseCategoryRepository expenseCategoryRepository,
                             PayslipRepository payslipRepository,
                             CourseRepository courseRepository,
                             CourseAssignmentRepository courseAssignmentRepository,
                             DataScopeHelper dataScopeHelper,
                             AuditService auditService,
                             PlatformTransactionManager transactionManager) {
        this.employeeRepository = employeeRepository;
        this.employeeContactRepository = employeeContactRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.locationRepository = locationRepository;
        this.employmentTypeRepository = employmentTypeRepository;
        this.holidayRepository = holidayRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.expenseClaimRepository = expenseClaimRepository;
        this.expenseCategoryRepository = expenseCategoryRepository;
        this.payslipRepository = payslipRepository;
        this.courseRepository = courseRepository;
        this.courseAssignmentRepository = courseAssignmentRepository;
        this.dataScopeHelper = dataScopeHelper;
        this.auditService = auditService;
        this.transactionManager = transactionManager;
    }

    public Map<String, Object> importEmployees(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("CSV file is required and must not be empty");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new BusinessException("Unable to read uploaded CSV file");
        }
        String content = new String(bytes, StandardCharsets.UTF_8);
        if (content.startsWith("\uFEFF")) content = content.substring(1);
        List<CsvRecord> records = parseCsv(content);
        if (records.isEmpty()) throw new BusinessException("CSV file has no header row");

        Map<String, Integer> columnIndex = resolveHeaders(records.get(0).cells());

        List<List<String>> dataRows = new ArrayList<>();
        List<Integer> dataLines = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            CsvRecord rec = records.get(i);
            if (isBlankRow(rec.cells())) continue;
            dataRows.add(rec.cells());
            dataLines.add(rec.lineNumber());
            if (dataRows.size() > MAX_IMPORT_ROWS) {
                throw new BusinessException("CSV exceeds maximum allowed rows (" + MAX_IMPORT_ROWS + ")");
            }
        }

        Map<String, Employee> empByCode = new HashMap<>();
        Set<String> usedCodes = new HashSet<>();
        Set<String> usedEmails = new HashSet<>();
        for (Employee e : employeeRepository.findAll()) {
            if (e.getEmployeeCode() != null) {
                empByCode.put(e.getEmployeeCode().trim().toLowerCase(Locale.ROOT), e);
                usedCodes.add(e.getEmployeeCode().trim().toLowerCase(Locale.ROOT));
            }
            if (e.getWorkEmail() != null) usedEmails.add(e.getWorkEmail().trim().toLowerCase(Locale.ROOT));
        }

        Map<String, Department> deptByCode = new HashMap<>();
        for (Department d : departmentRepository.findAll()) {
            if (d.getCode() != null) deptByCode.put(d.getCode().trim().toLowerCase(Locale.ROOT), d);
        }
        Map<String, Designation> desByCode = new HashMap<>();
        for (Designation d : designationRepository.findAll()) {
            if (d.getCode() != null) desByCode.put(d.getCode().trim().toLowerCase(Locale.ROOT), d);
        }
        Map<String, Location> locByCode = new HashMap<>();
        for (Location l : locationRepository.findAll()) {
            if (l.getCode() != null) locByCode.put(l.getCode().trim().toLowerCase(Locale.ROOT), l);
        }

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        List<Map<String, Object>> errors = new ArrayList<>();
        int total = dataRows.size();
        int created = 0;

        for (int i = 0; i < dataRows.size(); i++) {
            int rowNumber = dataLines.get(i);
            List<String> cells = dataRows.get(i);
            RowResult result = validateRow(cells, columnIndex, usedCodes, usedEmails, empByCode,
                    deptByCode, desByCode, locByCode);
            if (result.candidate() == null) {
                errors.add(errorEntry(rowNumber, result.field(), result.message()));
                continue;
            }

            RowCandidate candidate = result.candidate();
            try {
                Employee saved = txTemplate.execute(status -> {
                    Employee e = employeeRepository.save(candidate.employee());
                    if (candidate.mobile() != null && !candidate.mobile().isBlank()) {
                        EmployeeContact contact = new EmployeeContact();
                        contact.setEmployeeId(e.getId());
                        contact.setContactName(truncate(e.getFullName(), 120));
                        contact.setPhone(candidate.mobile());
                        contact.setRelationship("SELF");
                        contact.setActive(true);
                        employeeContactRepository.save(contact);
                    }
                    return e;
                });
                created++;
                String codeKey = saved.getEmployeeCode().trim().toLowerCase(Locale.ROOT);
                usedCodes.add(codeKey);
                usedEmails.add(saved.getWorkEmail().trim().toLowerCase(Locale.ROOT));
                empByCode.put(codeKey, saved);
            } catch (Exception ex) {
                String message = hasCause(ex, DataIntegrityViolationException.class)
                        ? "Employee code or work email already exists"
                        : "Failed to save employee: " + safeMessage(ex);
                errors.add(errorEntry(rowNumber, "employeeCode", message));
            }
        }

        int failed = total - created;
        auditService.logCurrent("EMPLOYEE.IMPORT", "EMPLOYEE", null,
                "Bulk CSV employee import: total=" + total + ", created=" + created + ", failed=" + failed);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("created", created);
        summary.put("failed", failed);
        summary.put("errors", errors);
        return summary;
    }

    private Map<String, Integer> resolveHeaders(List<String> headerCells) {
        Map<String, Integer> index = new HashMap<>();
        List<String> unknown = new ArrayList<>();
        for (int i = 0; i < headerCells.size(); i++) {
            String raw = headerCells.get(i);
            if (raw == null || raw.isBlank()) continue;
            String canonical = HEADER_ALIASES.get(normalizeHeader(raw));
            if (canonical == null) unknown.add(raw.trim());
            else index.putIfAbsent(canonical, i);
        }
        if (!unknown.isEmpty()) {
            throw new BusinessException("Unexpected CSV header column(s): " + String.join(", ", unknown)
                    + ". Expected headers: " + String.join(",", IMPORT_HEADERS));
        }
        List<String> missing = IMPORT_HEADERS.stream().filter(h -> !index.containsKey(h)).toList();
        if (!missing.isEmpty()) {
            throw new BusinessException("Missing CSV header column(s): " + String.join(", ", missing)
                    + ". Expected headers: " + String.join(",", IMPORT_HEADERS));
        }
        return index;
    }

    private RowResult validateRow(List<String> cells, Map<String, Integer> col,
                                  Set<String> usedCodes, Set<String> usedEmails,
                                  Map<String, Employee> empByCode,
                                  Map<String, Department> deptByCode,
                                  Map<String, Designation> desByCode,
                                  Map<String, Location> locByCode) {
        String code = cell(cells, col.get("employeeCode"));
        if (code.isEmpty()) return RowResult.error("employeeCode", "employeeCode is required");
        if (code.length() > 40) return RowResult.error("employeeCode", "employeeCode must be at most 40 characters");
        if (usedCodes.contains(code.toLowerCase(Locale.ROOT))) {
            return RowResult.error("employeeCode", "Employee code already exists: " + code);
        }

        String firstName = cell(cells, col.get("firstName"));
        if (firstName.isEmpty()) return RowResult.error("firstName", "firstName is required");
        if (firstName.length() > 100) return RowResult.error("firstName", "firstName must be at most 100 characters");

        String lastName = cell(cells, col.get("lastName"));
        if (lastName.isEmpty()) return RowResult.error("lastName", "lastName is required");
        if (lastName.length() > 100) return RowResult.error("lastName", "lastName must be at most 100 characters");

        String fullName = (firstName + " " + lastName).trim();
        if (fullName.length() > 200) return RowResult.error("firstName", "Full name is too long (max 200 characters)");

        String email = cell(cells, col.get("workEmail"));
        if (email.isEmpty()) return RowResult.error("workEmail", "workEmail is required");
        if (email.length() > 160) return RowResult.error("workEmail", "workEmail must be at most 160 characters");
        if (!isValidBasicEmail(email)) {
            return RowResult.error("workEmail", "Invalid workEmail format: " + email);
        }
        if (usedEmails.contains(email.toLowerCase(Locale.ROOT))) {
            return RowResult.error("workEmail", "Work email already exists: " + email);
        }

        String joiningRaw = cell(cells, col.get("joiningDate"));
        if (joiningRaw.isEmpty()) return RowResult.error("joiningDate", "joiningDate is required");
        LocalDate joiningDate;
        try {
            joiningDate = LocalDate.parse(joiningRaw, STRICT_ISO_DATE);
        } catch (Exception ex) {
            return RowResult.error("joiningDate", "joiningDate must be a valid date in yyyy-MM-dd format");
        }

        String mobile = cell(cells, col.get("mobile"));
        if (mobile.length() > 30) return RowResult.error("mobile", "mobile must be at most 30 characters");

        Department dept = null;
        String deptCode = cell(cells, col.get("departmentCode"));
        if (!deptCode.isEmpty()) {
            dept = deptByCode.get(deptCode.toLowerCase(Locale.ROOT));
            if (dept == null) return RowResult.error("departmentCode", "Unknown departmentCode: " + deptCode);
        }

        Designation des = null;
        String desCode = cell(cells, col.get("designationCode"));
        if (!desCode.isEmpty()) {
            des = desByCode.get(desCode.toLowerCase(Locale.ROOT));
            if (des == null) return RowResult.error("designationCode", "Unknown designationCode: " + desCode);
        }

        Location loc = null;
        String locCode = cell(cells, col.get("locationCode"));
        if (!locCode.isEmpty()) {
            loc = locByCode.get(locCode.toLowerCase(Locale.ROOT));
            if (loc == null) return RowResult.error("locationCode", "Unknown locationCode: " + locCode);
        }

        String empType = cell(cells, col.get("employmentType"));
        if (empType.isEmpty()) empType = "FULL_TIME";
        empType = empType.toUpperCase(Locale.ROOT);
        if (empType.length() > 40) return RowResult.error("employmentType", "employmentType must be at most 40 characters");

        Long managerId = null;
        String managerCode = cell(cells, col.get("reportingManagerCode"));
        if (!managerCode.isEmpty()) {
            if (managerCode.equalsIgnoreCase(code)) {
                return RowResult.error("reportingManagerCode", "Employee cannot report to themselves");
            }
            Employee manager = empByCode.get(managerCode.toLowerCase(Locale.ROOT));
            if (manager == null) {
                return RowResult.error("reportingManagerCode", "Unknown reportingManagerCode: " + managerCode);
            }
            managerId = manager.getId();
        }

        Employee e = new Employee();
        e.setEmployeeCode(code);
        e.setFirstName(firstName);
        e.setLastName(lastName);
        e.setFullName(fullName);
        e.setWorkEmail(email);
        e.setMobile(mobile.isEmpty() ? null : mobile);
        e.setJoiningDate(joiningDate);
        e.setEmploymentType(empType);
        e.setEmploymentStatus("ACTIVE");
        e.setActive(true);
        if (dept != null) e.setDepartmentId(dept.getId());
        if (des != null) e.setDesignationId(des.getId());
        if (loc != null) e.setLocationId(loc.getId());
        if (managerId != null) e.setReportingManagerId(managerId);

        return RowResult.ok(new RowCandidate(e, mobile.isEmpty() ? null : mobile));
    }

    public ResponseEntity<byte[]> employeeTemplate() {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("EMP-0101", "Aarav", "Patel", "aarav.patel@acme.local", "+91-9876500001", "2026-02-02",
                "ENG", "SENG", "HQ", "FULL_TIME", "EMP-0003"));
        rows.add(List.of("EMP-0102", "Diya", "Nair", "diya.nair@acme.local", "+91-9876500002", "2026-02-09",
                "HR", "HRX", "HQ", "FULL_TIME", "EMP-0002"));
        return csvResponse("employee-import-template.csv", writeCsv(new ArrayList<>(IMPORT_HEADERS), rows));
    }

    public ResponseEntity<byte[]> exportEmployeesCsv() {
        ExportTable table = employeesTable();
        auditExport("employees", table.rows().size(), true);
        return csvResponse(table.filenameBase() + ".csv", writeCsv(table.headers(), table.rows()));
    }

    public ResponseEntity<byte[]> exportDatasetCsv(String dataset) {
        ExportTable table = buildDataset(dataset);
        auditExport(table.filenameBase(), table.rows().size(), true);
        return csvResponse(table.filenameBase() + ".csv", writeCsv(table.headers(), table.rows()));
    }

    public ResponseEntity<byte[]> exportDatasetXlsx(String dataset) {
        ExportTable table = buildDataset(dataset);
        auditExport(table.filenameBase(), table.rows().size(), true);
        return xlsxResponse(table.filenameBase() + ".xlsx", writeXlsx(table));
    }

    private void auditExport(String dataset, int count, boolean maskLogged) {
        UserPrincipal principal = currentPrincipalSafe();
        auditService.logCurrent("BULK.EXPORT", dataset.toUpperCase(Locale.ROOT), null,
                "Exported dataset " + dataset + " (" + count + " rows)");
        if (maskLogged && principal != null) {
            auditService.logSensitiveAccess(principal.getUsername(), dataset.toUpperCase(Locale.ROOT), null,
                    "dataset-columns", "Bulk dataset export: " + dataset);
        }
    }

    private ExportTable buildDataset(String rawDataset) {
        String dataset = normalizeDataset(rawDataset);
        String[] allowed = switch (dataset) {
            case "employees" -> new String[]{"REPORT.EXPORT", "EMPLOYEE.EXPORT", "EMPLOYEE.VIEW.OWN"};
            case "leave-requests" -> new String[]{"REPORT.EXPORT", "LEAVE.VIEW.OWN", "LEAVE.REPORT.VIEW"};
            case "leave-balances" -> new String[]{"REPORT.EXPORT", "LEAVE.VIEW.OWN", "LEAVE.REPORT.VIEW"};
            case "attendance" -> new String[]{"REPORT.EXPORT", "ATTENDANCE.VIEW.OWN", "REPORT.ATTENDANCE.VIEW"};
            case "expense-claims" -> new String[]{"REPORT.EXPORT", "REIMBURSEMENT.VIEW.OWN", "REIMBURSEMENT.REPORT.VIEW", "REPORT.REIMBURSEMENT.VIEW"};
            case "payslips" -> new String[]{"REPORT.EXPORT", "PAYROLL.VIEW.OWN", "PAYROLL.VIEW.ALL"};
            case "departments" -> new String[]{"REPORT.EXPORT", "ORG.MASTER.VIEW"};
            case "holidays" -> new String[]{"REPORT.EXPORT", "ORG.MASTER.VIEW"};
            case "training-assignments" -> new String[]{"REPORT.EXPORT", "TRAINING.VIEW", "TRAINING.REPORT.VIEW"};
            default -> throw new BusinessException("Unsupported export dataset: " + rawDataset);
        };

        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!principal.hasAnyPermission(allowed)) {
            throw new AccessDeniedException("You do not have permission to export dataset " + dataset);
        }

        return switch (dataset) {
            case "employees" -> employeesTable();
            case "leave-requests" -> leaveRequestsTable();
            case "leave-balances" -> leaveBalancesTable();
            case "attendance" -> attendanceTable();
            case "expense-claims" -> expenseClaimsTable();
            case "payslips" -> payslipsTable();
            case "departments" -> departmentsTable();
            case "holidays" -> holidaysTable();
            case "training-assignments" -> trainingAssignmentsTable();
            default -> throw new BusinessException("Unsupported export dataset: " + rawDataset);
        };
    }

    private static String normalizeDataset(String raw) {
        if (raw == null) return "";
        String d = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        return switch (d) {
            case "employee" -> "employees";
            case "leave-request", "leaverequests" -> "leave-requests";
            case "leave-balance", "leavebalances" -> "leave-balances";
            case "attendance-record", "attendance-records" -> "attendance";
            case "expense-claim", "claims", "claim", "expenseclaims" -> "expense-claims";
            case "payslip" -> "payslips";
            case "department" -> "departments";
            case "holiday" -> "holidays";
            case "training-assignment", "trainingassignment", "trainingassignments" -> "training-assignments";
            default -> d;
        };
    }

    private ExportTable employeesTable() {
        Set<Long> allowedIds = scopedEmployeeIds("EMPLOYEE.VIEW.OWN");
        boolean canViewSensitive = UserDetailsServiceImpl.current().hasPermission("EMPLOYEE.VIEW.SENSITIVE");
        Map<Long, Department> depts = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, d -> d, (a, b) -> a));
        Map<Long, Designation> designations = designationRepository.findAll().stream()
                .collect(Collectors.toMap(Designation::getId, d -> d, (a, b) -> a));
        Map<Long, Location> locations = locationRepository.findAll().stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, String> empCodes = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getEmployeeCode, (a, b) -> a));

        List<Employee> employees = employeeRepository.findAll().stream()
                .filter(e -> allowedIds == null || allowedIds.contains(e.getId()))
                .sorted(Comparator.comparing(Employee::getId))
                .toList();

        List<String> headers = List.of("Employee Code", "First Name", "Last Name", "Full Name", "Work Email", "Mobile",
                "Joining Date", "Employment Type", "Employment Status", "Department Code", "Department",
                "Designation Code", "Designation", "Location Code", "Location", "Reporting Manager Code",
                "PAN Number", "Aadhaar Number", "Bank Account Number", "Bank IFSC");
        List<List<Object>> rows = new ArrayList<>();
        for (Employee e : employees) {
            Department dept = e.getDepartmentId() == null ? null : depts.get(e.getDepartmentId());
            Designation des = e.getDesignationId() == null ? null : designations.get(e.getDesignationId());
            Location loc = e.getLocationId() == null ? null : locations.get(e.getLocationId());
            List<Object> r = new ArrayList<>();
            r.add(e.getEmployeeCode());
            r.add(e.getFirstName());
            r.add(e.getLastName());
            r.add(e.getFullName());
            r.add(e.getWorkEmail());
            r.add(e.getMobile());
            r.add(e.getJoiningDate());
            r.add(e.getEmploymentType());
            r.add(e.getEmploymentStatus());
            r.add(dept != null ? dept.getCode() : "");
            r.add(dept != null ? dept.getName() : "");
            r.add(des != null ? des.getCode() : "");
            r.add(des != null ? des.getName() : "");
            r.add(loc != null ? loc.getCode() : "");
            r.add(loc != null ? loc.getName() : "");
            r.add(e.getReportingManagerId() != null ? empCodes.getOrDefault(e.getReportingManagerId(), "") : "");
            r.add(canViewSensitive ? emptyIfNull(e.getPanNumber()) : maskLast4(e.getPanNumber()));
            r.add(canViewSensitive ? emptyIfNull(e.getAadhaarNumber()) : maskLast4(e.getAadhaarNumber()));
            r.add(canViewSensitive ? emptyIfNull(e.getBankAccountNumber()) : maskLast4(e.getBankAccountNumber()));
            r.add(canViewSensitive ? emptyIfNull(e.getBankIfsc()) : maskLast4(e.getBankIfsc()));
            rows.add(r);
        }
        return new ExportTable("employees", headers, rows);
    }

    private ExportTable leaveRequestsTable() {
        Set<Long> allowedIds = scopedEmployeeIds("LEAVE.VIEW.OWN");
        Map<Long, Employee> emps = employeeMap();
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, t -> t, (a, b) -> a));
        List<String> headers = List.of("Employee Code", "Employee Name", "Leave Type Code", "Leave Type",
                "Start Date", "End Date", "Days", "Half Day", "Status");
        List<List<Object>> rows = new ArrayList<>();
        leaveRequestRepository.findAll().stream()
                .filter(r -> allowedIds == null || allowedIds.contains(r.getEmployeeId()))
                .sorted(Comparator.comparing(LeaveRequest::getStartDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .forEach(r -> {
                    Employee e = emps.get(r.getEmployeeId());
                    LeaveType t = types.get(r.getLeaveTypeId());
                    List<Object> row = new ArrayList<>();
                    row.add(e != null ? e.getEmployeeCode() : "");
                    row.add(e != null ? e.getFullName() : "");
                    row.add(t != null ? t.getCode() : "");
                    row.add(t != null ? t.getName() : "");
                    row.add(r.getStartDate());
                    row.add(r.getEndDate());
                    row.add(nz(r.getDays()));
                    row.add(r.isHalfDay() ? "Yes" : "No");
                    row.add(r.getStatus());
                    rows.add(row);
                });
        return new ExportTable("leave-requests", headers, rows);
    }

    private ExportTable leaveBalancesTable() {
        Set<Long> allowedIds = scopedEmployeeIds("LEAVE.VIEW.OWN");
        Map<Long, Employee> emps = employeeMap();
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, t -> t, (a, b) -> a));
        List<String> headers = List.of("Employee Code", "Employee Name", "Leave Type", "Year", "Entitlement",
                "Accrued", "Used", "Pending", "Carried Forward", "Adjusted", "Available");
        List<List<Object>> rows = new ArrayList<>();
        leaveBalanceRepository.findAll().stream()
                .filter(b -> allowedIds == null || allowedIds.contains(b.getEmployeeId()))
                .sorted(Comparator.comparing(LeaveBalance::getYear).thenComparing(LeaveBalance::getId))
                .forEach(b -> {
                    Employee e = emps.get(b.getEmployeeId());
                    LeaveType t = types.get(b.getLeaveTypeId());
                    BigDecimal available = nz(b.getAccrued()).add(nz(b.getCarriedForward()))
                            .add(nz(b.getAdjusted())).subtract(nz(b.getUsed())).subtract(nz(b.getPending()));
                    List<Object> row = new ArrayList<>();
                    row.add(e != null ? e.getEmployeeCode() : "");
                    row.add(e != null ? e.getFullName() : "");
                    row.add(t != null ? t.getName() : "");
                    row.add(b.getYear());
                    row.add(nz(b.getEntitlement()));
                    row.add(nz(b.getAccrued()));
                    row.add(nz(b.getUsed()));
                    row.add(nz(b.getPending()));
                    row.add(nz(b.getCarriedForward()));
                    row.add(nz(b.getAdjusted()));
                    row.add(available);
                    rows.add(row);
                });
        return new ExportTable("leave-balances", headers, rows);
    }

    private ExportTable attendanceTable() {
        Set<Long> allowedIds = scopedEmployeeIds("ATTENDANCE.VIEW.OWN");
        Map<Long, Employee> emps = employeeMap();
        List<String> headers = List.of("Employee Code", "Employee Name", "Attendance Date", "Status", "Check In",
                "Check Out", "Work Hours", "Late Minutes", "Early Departure Minutes");
        List<List<Object>> rows = new ArrayList<>();
        attendanceRecordRepository.findAll().stream()
                .filter(r -> allowedIds == null || allowedIds.contains(r.getEmployeeId()))
                .sorted(Comparator.comparing(AttendanceRecord::getAttendanceDate).thenComparing(AttendanceRecord::getId))
                .forEach(r -> {
                    Employee e = emps.get(r.getEmployeeId());
                    List<Object> row = new ArrayList<>();
                    row.add(e != null ? e.getEmployeeCode() : "");
                    row.add(e != null ? e.getFullName() : "");
                    row.add(r.getAttendanceDate());
                    row.add(r.getStatus());
                    row.add(formatDateTime(r.getCheckIn()));
                    row.add(formatDateTime(r.getCheckOut()));
                    row.add(nz(r.getWorkHours()));
                    row.add(r.getLateMinutes());
                    row.add(r.getEarlyDepartureMinutes());
                    rows.add(row);
                });
        return new ExportTable("attendance", headers, rows);
    }

    private ExportTable expenseClaimsTable() {
        Set<Long> allowedIds = scopedEmployeeIds("REIMBURSEMENT.VIEW.OWN");
        Map<Long, Employee> emps = employeeMap();
        Map<Long, ExpenseCategory> categories = expenseCategoryRepository.findAll().stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, c -> c, (a, b) -> a));
        List<String> headers = List.of("Claim Number", "Employee Code", "Employee Name", "Category", "Title",
                "Claim Date", "Total Amount", "Status", "Payment Mode", "Payment Date");
        List<List<Object>> rows = new ArrayList<>();
        expenseClaimRepository.findAll().stream()
                .filter(c -> allowedIds == null || allowedIds.contains(c.getEmployeeId()))
                .sorted(Comparator.comparing(ExpenseClaim::getClaimDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .forEach(c -> {
                    Employee e = emps.get(c.getEmployeeId());
                    ExpenseCategory cat = categories.get(c.getCategoryId());
                    List<Object> row = new ArrayList<>();
                    row.add(c.getClaimNumber());
                    row.add(e != null ? e.getEmployeeCode() : "");
                    row.add(e != null ? e.getFullName() : "");
                    row.add(cat != null ? cat.getName() : "");
                    row.add(c.getTitle());
                    row.add(c.getClaimDate());
                    row.add(nz(c.getTotalAmount()));
                    row.add(c.getStatus());
                    row.add(c.getPaymentMode());
                    row.add(c.getPaymentDate());
                    rows.add(row);
                });
        return new ExportTable("expense-claims", headers, rows);
    }

    private ExportTable payslipsTable() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean canViewAll = principal.hasPermission("PAYROLL.VIEW.ALL");
        boolean canViewOwn = principal.hasPermission("PAYROLL.VIEW.OWN");
        boolean maskAmounts = !canViewAll && !canViewOwn;

        Set<Long> allowedIds;
        if (canViewAll) {
            allowedIds = dataScopeHelper.allowedEmployeeIds("PAYROLL.VIEW.ALL");
        } else {
            Long ownId = principal.getEmployeeId();
            allowedIds = ownId != null ? Set.of(ownId) : Set.of();
        }
        if (allowedIds != null) {
            Set<Long> copy = new HashSet<>(allowedIds);
            Long ownId = principal.getEmployeeId();
            if (ownId != null) copy.add(ownId);
            allowedIds = copy;
        }

        Set<Long> finalAllowedIds = allowedIds;
        Map<Long, Employee> emps = employeeMap();
        List<String> headers = List.of("Employee Code", "Employee Name", "Period Year", "Period Month",
                "Gross Amount", "Earnings", "Deductions", "Net Amount", "Issued At", "Published");
        List<List<Object>> rows = new ArrayList<>();
        payslipRepository.findAll().stream()
                .filter(p -> finalAllowedIds == null || finalAllowedIds.contains(p.getEmployeeId()))
                .sorted(Comparator.comparing(Payslip::getPeriodYear).thenComparing(Payslip::getPeriodMonth).thenComparing(Payslip::getId))
                .forEach(p -> {
                    Employee e = emps.get(p.getEmployeeId());
                    List<Object> row = new ArrayList<>();
                    row.add(e != null ? e.getEmployeeCode() : "");
                    row.add(e != null ? e.getFullName() : "");
                    row.add(p.getPeriodYear());
                    row.add(p.getPeriodMonth());
                    row.add(maskAmounts ? "******" : nz(p.getGrossAmount()));
                    row.add(maskAmounts ? "******" : nz(p.getEarnings()));
                    row.add(maskAmounts ? "******" : nz(p.getDeductions()));
                    row.add(maskAmounts ? "******" : nz(p.getNetAmount()));
                    row.add(formatDateTime(p.getIssuedAt()));
                    row.add(p.isPublished() ? "Yes" : "No");
                    rows.add(row);
                });
        return new ExportTable("payslips", headers, rows);
    }

    private ExportTable departmentsTable() {
        Map<Long, Department> depts = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, d -> d, (a, b) -> a));
        Map<Long, String> empCodes = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getEmployeeCode, (a, b) -> a));
        List<String> headers = List.of("Code", "Name", "Description", "Cost Center", "Head Employee Code", "Active");
        List<List<Object>> rows = new ArrayList<>();
        departmentRepository.findAll().stream()
                .sorted(Comparator.comparing(Department::getCode, Comparator.nullsLast(String::compareTo)))
                .forEach(d -> rows.add(Arrays.asList(d.getCode(), d.getName(), emptyIfNull(d.getDescription()),
                        emptyIfNull(d.getCostCenter()),
                        d.getHeadEmployeeId() != null ? empCodes.getOrDefault(d.getHeadEmployeeId(), "") : "",
                        d.isActive() ? "Yes" : "No")));
        return new ExportTable("departments", headers, rows);
    }

    private ExportTable holidaysTable() {
        Map<Long, Location> locations = locationRepository.findAll().stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        List<String> headers = List.of("Name", "Holiday Date", "Holiday Type", "Location", "Optional", "Description");
        List<List<Object>> rows = new ArrayList<>();
        holidayRepository.findAll().stream()
                .sorted(Comparator.comparing(Holiday::getHolidayDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(h -> {
                    Location loc = h.getLocationId() == null ? null : locations.get(h.getLocationId());
                    rows.add(Arrays.asList(h.getName(), h.getHolidayDate(), h.getHolidayType(),
                            loc != null ? loc.getName() : "All", h.isOptional() ? "Yes" : "No",
                            emptyIfNull(h.getDescription())));
                });
        return new ExportTable("holidays", headers, rows);
    }

    private ExportTable trainingAssignmentsTable() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Set<Long> allowedIds;
        if (principal.hasPermission("TRAINING.REPORT.VIEW")) {
            allowedIds = scopedEmployeeIds("EMPLOYEE.VIEW.OWN");
        } else {
            allowedIds = principal.getEmployeeId() != null ? Set.of(principal.getEmployeeId()) : Set.of();
        }
        Map<Long, Employee> emps = employeeMap();
        Map<Long, Course> courses = courseRepository.findAll().stream()
                .collect(Collectors.toMap(Course::getId, c -> c, (a, b) -> a));
        List<String> headers = List.of("Course Code", "Course Title", "Employee Code", "Employee Name",
                "Assigned Date", "Due Date", "Status");
        List<List<Object>> rows = new ArrayList<>();
        courseAssignmentRepository.findAll().stream()
                .filter(a -> allowedIds == null || allowedIds.contains(a.getEmployeeId()))
                .sorted(Comparator.comparing(CourseAssignment::getDueDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(a -> {
                    Course c = courses.get(a.getCourseId());
                    Employee e = emps.get(a.getEmployeeId());
                    rows.add(Arrays.asList(c != null ? c.getCode() : "", c != null ? c.getTitle() : "",
                            e != null ? e.getEmployeeCode() : "", e != null ? e.getFullName() : "",
                            a.getAssignedDate(), a.getDueDate(), a.getStatus()));
                });
        return new ExportTable("training-assignments", headers, rows);
    }

    private Set<Long> scopedEmployeeIds(String permissionCode) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(permissionCode);
        if (allowed == null) return null;
        Set<Long> ids = new HashSet<>(allowed);
        UserPrincipal principal = currentPrincipalSafe();
        if (principal != null && principal.getEmployeeId() != null) ids.add(principal.getEmployeeId());
        return ids;
    }

    private Map<Long, Employee> employeeMap() {
        return employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, e -> e, (a, b) -> a));
    }

    private static UserPrincipal currentPrincipalSafe() {
        try {
            return UserDetailsServiceImpl.current();
        } catch (Exception ex) {
            return null;
        }
    }

    private static byte[] writeCsv(List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder();
        appendCsvLine(sb, headers.stream().map(h -> (Object) h).toList());
        for (List<Object> row : rows) appendCsvLine(sb, row);
        byte[] body = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[UTF8_BOM.length + body.length];
        System.arraycopy(UTF8_BOM, 0, out, 0, UTF8_BOM.length);
        System.arraycopy(body, 0, out, UTF8_BOM.length, body.length);
        return out;
    }

    private static void appendCsvLine(StringBuilder sb, List<Object> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCsv(values.get(i)));
        }
        sb.append("\r\n");
    }

    private static String escapeCsv(Object value) {
        if (value == null) return "";
        if (value instanceof BigDecimal bd) return bd.toPlainString();
        if (value instanceof Number) return value.toString();
        String s = String.valueOf(value);
        if (!s.isEmpty()) {
            char c = s.charAt(0);
            boolean numericNegative = c == '-' && s.length() > 1 && isNumericString(s);
            if (c == '=' || c == '+' || c == '@' || c == '\t' || c == '\r' || (c == '-' && !numericNegative)) {
                s = "'" + s;
            }
        }
        boolean needsQuotes = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0
                || (!s.isEmpty() && (Character.isWhitespace(s.charAt(0)) || Character.isWhitespace(s.charAt(s.length() - 1))));
        if (needsQuotes) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static boolean isNumericString(String s) {
        try {
            new BigDecimal(s.trim());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private byte[] writeXlsx(ExportTable table) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(WorkbookUtil.createSafeSheetName(table.filenameBase()));

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerFont.setFontHeightInPoints((short) 11);

            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setWrapText(true);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            Font bodyFont = wb.createFont();
            bodyFont.setFontHeightInPoints((short) 10);
            CellStyle textStyle = wb.createCellStyle();
            textStyle.setFont(bodyFont);
            textStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            DataFormat format = wb.createDataFormat();
            CellStyle intStyle = wb.createCellStyle();
            intStyle.cloneStyleFrom(textStyle);
            intStyle.setDataFormat(format.getFormat("#,##0"));

            CellStyle decStyle = wb.createCellStyle();
            decStyle.cloneStyleFrom(textStyle);
            decStyle.setDataFormat(format.getFormat("#,##0.00"));

            Font totalFont = wb.createFont();
            totalFont.setBold(true);
            CellStyle totalTextStyle = wb.createCellStyle();
            totalTextStyle.setFont(totalFont);
            totalTextStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalTextStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalTextStyle.setBorderTop(BorderStyle.THIN);

            CellStyle totalIntStyle = wb.createCellStyle();
            totalIntStyle.cloneStyleFrom(totalTextStyle);
            totalIntStyle.setDataFormat(format.getFormat("#,##0"));

            CellStyle totalDecStyle = wb.createCellStyle();
            totalDecStyle.cloneStyleFrom(totalTextStyle);
            totalDecStyle.setDataFormat(format.getFormat("#,##0.00"));

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(24);
            for (int c = 0; c < table.headers().size(); c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(table.headers().get(c));
                cell.setCellStyle(headerStyle);
            }
            sheet.createFreezePane(0, 1);

            int rowIdx = 1;
            for (List<Object> rowData : table.rows()) {
                Row row = sheet.createRow(rowIdx++);
                for (int c = 0; c < table.headers().size(); c++) {
                    Object value = c < rowData.size() ? rowData.get(c) : null;
                    writeCell(row.createCell(c), value, textStyle, intStyle, decStyle);
                }
            }

            boolean hasTotals = addTotalsRow(sheet, rowIdx, table, totalTextStyle, totalIntStyle, totalDecStyle);

            int cols = Math.max(table.headers().size(), 1);
            for (int c = 0; c < cols; c++) {
                try {
                    sheet.autoSizeColumn(c);
                } catch (Exception ignored) {
                }
                int headerLen = table.headers().get(c).length();
                int current = sheet.getColumnWidth(c);
                int width = Math.max(current, (headerLen + 4) * 256);
                sheet.setColumnWidth(c, Math.min(Math.max(width, 12 * 256), 60 * 256));
            }

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new BusinessException("Failed to generate XLSX export: " + ex.getMessage());
        }
    }

    private static boolean addTotalsRow(Sheet sheet, int rowIdx, ExportTable table,
                                        CellStyle textStyle, CellStyle intStyle, CellStyle decStyle) {
        if (table.rows().isEmpty()) return false;
        List<BigDecimal> sums = new ArrayList<>(Collections.nCopies(table.headers().size(), null));
        List<Boolean> allNumeric = new ArrayList<>(Collections.nCopies(table.headers().size(), true));
        boolean any = false;

        for (int c = 0; c < table.headers().size(); c++) {
            if (!isSummableColumn(table.headers().get(c))) {
                allNumeric.set(c, false);
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            boolean found = false;
            for (List<Object> row : table.rows()) {
                Object v = c < row.size() ? row.get(c) : null;
                if (v == null || (v instanceof String s && s.isBlank())) continue;
                if (v instanceof Number n) {
                    if (v instanceof BigDecimal bd) sum = sum.add(bd);
                    else if (v instanceof Double || v instanceof Float) sum = sum.add(BigDecimal.valueOf(n.doubleValue()));
                    else sum = sum.add(BigDecimal.valueOf(n.longValue()));
                    found = true;
                } else {
                    allNumeric.set(c, false);
                    break;
                }
            }
            if (found && allNumeric.get(c)) {
                sums.set(c, sum);
                any = true;
            }
        }

        if (!any) return false;
        Row totalRow = sheet.createRow(rowIdx);
        for (int c = 0; c < table.headers().size(); c++) {
            Cell cell = totalRow.createCell(c);
            BigDecimal sum = sums.get(c);
            if (sum == null) {
                if (c == 0) cell.setCellValue("Total");
                cell.setCellStyle(textStyle);
            } else {
                cell.setCellValue(sum.setScale(2, RoundingMode.HALF_UP).doubleValue());
                cell.setCellStyle(decStyle);
            }
        }
        return true;
    }

    private static boolean isSummableColumn(String header) {
        String h = header.toLowerCase(Locale.ROOT);
        return !h.contains("id") && !h.contains("year") && !h.contains("month") && !h.contains("code");
    }

    private static void writeCell(Cell cell, Object value, CellStyle textStyle, CellStyle intStyle, CellStyle decStyle) {
        if (value == null) {
            cell.setCellValue("");
            cell.setCellStyle(textStyle);
        } else if (value instanceof BigDecimal || value instanceof Double || value instanceof Float) {
            cell.setCellValue(((Number) value).doubleValue());
            cell.setCellStyle(decStyle);
        } else if (value instanceof Number n) {
            cell.setCellValue(n.longValue());
            cell.setCellStyle(intStyle);
        } else if (value instanceof LocalDate d) {
            cell.setCellValue(d.toString());
            cell.setCellStyle(textStyle);
        } else if (value instanceof Boolean b) {
            cell.setCellValue(b);
            cell.setCellStyle(textStyle);
        } else {
            String s = String.valueOf(value);
            if (!s.isEmpty() && (s.charAt(0) == '=' || s.charAt(0) == '+' || s.charAt(0) == '@')) s = "'" + s;
            cell.setCellValue(s);
            cell.setCellStyle(textStyle);
        }
    }

    private static List<CsvRecord> parseCsv(String content) {
        List<CsvRecord> records = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldStarted = false;
        int line = 1;
        int recordStartLine = 1;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                    if (c == '\n') line++;
                    else if (c == '\r' && (i + 1 >= content.length() || content.charAt(i + 1) != '\n')) line++;
                }
            } else if (c == '"' && !fieldStarted && field.isEmpty()) {
                inQuotes = true;
                fieldStarted = true;
            } else if (c == ',') {
                currentRow.add(field.toString());
                field.setLength(0);
                fieldStarted = false;
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') i++;
                currentRow.add(field.toString());
                field.setLength(0);
                fieldStarted = false;
                records.add(new CsvRecord(recordStartLine, currentRow));
                currentRow = new ArrayList<>();
                line++;
                recordStartLine = line;
            } else {
                field.append(c);
                fieldStarted = true;
            }
        }

        if (inQuotes) throw new BusinessException("Malformed CSV: unclosed quoted field");
        if (!currentRow.isEmpty() || field.length() > 0 || fieldStarted) {
            currentRow.add(field.toString());
            records.add(new CsvRecord(recordStartLine, currentRow));
        }
        return records;
    }

    private static boolean isBlankRow(List<String> cells) {
        for (String s : cells) if (s != null && !s.isBlank()) return false;
        return true;
    }

    private static String cell(List<String> cells, Integer index) {
        if (index == null || index >= cells.size()) return "";
        String s = cells.get(index);
        return s == null ? "" : s.trim();
    }

    private static String normalizeHeader(String raw) {
        if (raw == null) return "";
        return raw.replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static boolean isValidBasicEmail(String email) {
        int at = email.indexOf('@');
        return at > 0 && at == email.lastIndexOf('@') && at < email.length() - 1
                && !email.contains(" ") && !email.startsWith(".") && !email.endsWith(".");
    }

    private static Map<String, Object> errorEntry(int row, String field, String message) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("row", row);
        err.put("field", field == null ? "row" : field);
        err.put("message", message == null ? "Invalid row" : truncate(message, 250));
        return err;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static String emptyIfNull(String s) {
        return s == null ? "" : s;
    }

    private static String maskLast4(String s) {
        if (s == null || s.isBlank()) return "";
        String clean = s.trim();
        return "****" + (clean.length() <= 4 ? clean : clean.substring(clean.length() - 4));
    }

    private static BigDecimal nz(BigDecimal b) {
        return b == null ? BigDecimal.ZERO : b;
    }

    private static String formatDateTime(LocalDateTime dt) {
        return dt == null ? "" : dt.toString().replace('T', ' ');
    }

    private static boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        Throwable cur = t;
        while (cur != null) {
            if (type.isInstance(cur)) return true;
            cur = cur.getCause();
        }
        return false;
    }

    private static String safeMessage(Throwable t) {
        Throwable cur = t;
        String msg = t.getMessage();
        while (cur != null) {
            if (cur instanceof DataIntegrityViolationException) {
                return "duplicate or invalid constraint value";
            }
            cur = cur.getCause();
        }
        if (msg == null || msg.isBlank()) return t.getClass().getSimpleName();
        int nl = msg.indexOf('\n');
        return nl >= 0 ? msg.substring(0, nl) : msg;
    }

    private static ResponseEntity<byte[]> csvResponse(String filename, byte[] body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body);
    }

    private static ResponseEntity<byte[]> xlsxResponse(String filename, byte[] body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }
}
