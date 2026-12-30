package com.hrms.payroll;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.audit.AuditService;
import com.hrms.common.*;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.*;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.PermissionMatcher;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PayrollService {

    private static final String VIEW_ALL = "PAYROLL.VIEW.ALL";
    private static final String VIEW_OWN = "PAYROLL.VIEW.OWN";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final Set<String> INPUT_SOURCES = Set.of("BONUS", "INCENTIVE", "ADHOC", "ATTENDANCE", "LEAVE");
    private static final Set<String> ABSENT_STATUSES = Set.of("ABSENT", "UNPAID_LEAVE", "LOP", "LEAVE_WITHOUT_PAY");

    private final PayrollPeriodRepository periodRepository;
    private final PayrollInputRepository inputRepository;
    private final PayrollRunRepository runRepository;
    private final PayrollLineRepository lineRepository;
    private final PayslipRepository payslipRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeSalaryRepository employeeSalaryRepository;
    private final SalaryStructureComponentRepository structureComponentRepository;
    private final SalaryComponentRepository componentRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public PayrollService(PayrollPeriodRepository periodRepository,
                          PayrollInputRepository inputRepository,
                          PayrollRunRepository runRepository,
                          PayrollLineRepository lineRepository,
                          PayslipRepository payslipRepository,
                          EmployeeRepository employeeRepository,
                          EmployeeSalaryRepository employeeSalaryRepository,
                          SalaryStructureComponentRepository structureComponentRepository,
                          SalaryComponentRepository componentRepository,
                          AttendanceRecordRepository attendanceRecordRepository,
                          UserAccountRepository userAccountRepository,
                          UserRoleRepository userRoleRepository,
                          RoleRepository roleRepository,
                          RolePermissionRepository rolePermissionRepository,
                          PermissionRepository permissionRepository,
                          NotificationService notificationService,
                          AuditService auditService,
                          DataScopeHelper dataScopeHelper) {
        this.periodRepository = periodRepository;
        this.inputRepository = inputRepository;
        this.runRepository = runRepository;
        this.lineRepository = lineRepository;
        this.payslipRepository = payslipRepository;
        this.employeeRepository = employeeRepository;
        this.employeeSalaryRepository = employeeSalaryRepository;
        this.structureComponentRepository = structureComponentRepository;
        this.componentRepository = componentRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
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
    public PayrollInput addInput(AddInputRequest request) {
        PayrollPeriod period = periodRepository.findById(request.getPeriodId())
                .orElseThrow(() -> new ResourceNotFoundException("PayrollPeriod", request.getPeriodId()));
        if ("LOCKED".equals(period.getStatus()) || "FINALIZED".equals(period.getStatus())) {
            throw new BusinessException("Payroll inputs cannot be added to a finalized or locked period");
        }
        if (!employeeRepository.existsById(request.getEmployeeId())) {
            throw new ResourceNotFoundException("Employee", request.getEmployeeId());
        }
        SalaryComponent component = componentRepository.findById(request.getComponentId())
                .orElseThrow(() -> new ResourceNotFoundException("SalaryComponent", request.getComponentId()));
        String source = request.getSource() == null ? "ADHOC" : request.getSource().trim().toUpperCase(Locale.ROOT);
        if (!INPUT_SOURCES.contains(source)) throw new BusinessException("Invalid input source: " + request.getSource());
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Input amount must be greater than zero");
        }
        PayrollInput input = new PayrollInput();
        input.setPeriodId(period.getId());
        input.setEmployeeId(request.getEmployeeId());
        input.setComponentId(component.getId());
        input.setAmount(money(request.getAmount()));
        input.setRemarks(request.getRemarks());
        input.setSource(source);
        PayrollInput saved = inputRepository.save(input);
        auditService.logCurrent("CREATE", "PAYROLL_INPUT", saved.getId(),
                "Added " + source + " input of " + saved.getAmount() + " for employee #" + saved.getEmployeeId()
                        + " in period #" + period.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<PayrollInput> listInputs(Long periodId) {
        return periodId == null ? inputRepository.findAll() : inputRepository.findByPeriodIdOrderByIdAsc(periodId);
    }

    @Transactional
    public Map<String, Object> calculate(Long periodId) {
        PayrollPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollPeriod", periodId));
        if ("LOCKED".equals(period.getStatus()) || "FINALIZED".equals(period.getStatus())) {
            throw new BusinessException("Cannot calculate payroll for a finalized or locked period");
        }
        PayrollRun existing = runRepository.findFirstByPeriodIdOrderByRunNumberDesc(periodId).orElse(null);
        if (existing != null && ("APPROVED".equals(existing.getStatus()) || "FINALIZED".equals(existing.getStatus()))) {
            throw new BusinessException("A payroll run for this period has already been approved or finalized");
        }
        PayrollRun run = existing != null ? existing : new PayrollRun();
        if (run.getPeriodId() == null) {
            run.setPeriodId(periodId);
            run.setRunNumber((int) runRepository.countByPeriodId(periodId) + 1);
        }
        run.setStatus("PREVIEW");
        run.setCalculatedAt(LocalDateTime.now());
        run.setApprovedBy(null);
        run.setApprovedAt(null);
        if ("OPEN".equals(period.getStatus())) {
            period.setStatus("REVIEW");
            periodRepository.save(period);
        }

        List<Employee> activeEmployees = employeeRepository.findAll().stream()
                .filter(e -> e.isActive() && "ACTIVE".equalsIgnoreCase(e.getEmploymentStatus()))
                .toList();
        Map<Long, Employee> employeeById = activeEmployees.stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<Long, List<EmployeeSalary>> salariesByEmployee = employeeSalaryRepository
                .findByEmployeeIdInAndStatus(employeeById.keySet(), "ACTIVE").stream()
                .filter(s -> s.getEffectiveFrom() == null || !s.getEffectiveFrom().isAfter(period.getEndDate()))
                .filter(s -> s.getEffectiveTo() == null || !s.getEffectiveTo().isBefore(period.getStartDate()))
                .collect(Collectors.groupingBy(EmployeeSalary::getEmployeeId));

        Map<Long, List<PayrollInput>> inputsByEmployee = inputRepository.findByPeriodIdOrderByIdAsc(periodId).stream()
                .collect(Collectors.groupingBy(PayrollInput::getEmployeeId));
        Map<Long, SalaryComponent> componentById = componentRepository.findAll().stream()
                .collect(Collectors.toMap(SalaryComponent::getId, c -> c));
        Map<Long, List<SalaryStructureComponent>> structureComponentsByStructure = structureComponentRepository.findAll().stream()
                .collect(Collectors.groupingBy(SalaryStructureComponent::getStructureId));

        int workingDays = countWorkingDays(period.getStartDate(), period.getEndDate());
        PayrollRun savedRun = runRepository.save(run);
        lineRepository.deleteByRunId(savedRun.getId());

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        int count = 0;

        List<EmployeeSalary> effectiveSalaries = salariesByEmployee.values().stream()
                .map(list -> list.stream()
                        .max(Comparator.comparing(s -> s.getEffectiveFrom() == null ? LocalDate.MIN : s.getEffectiveFrom()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        for (EmployeeSalary effective : effectiveSalaries) {
            Employee employee = employeeById.get(effective.getEmployeeId());
            if (employee == null) continue;
            BigDecimal gross = money(effective.getGrossSalary() == null ? BigDecimal.ZERO : effective.getGrossSalary());
            BigDecimal earnings = BigDecimal.ZERO;
            BigDecimal deductions = BigDecimal.ZERO;
            Map<String, BigDecimal> breakdown = new LinkedHashMap<>();
            List<SalaryStructureComponent> mappings = structureComponentsByStructure
                    .getOrDefault(effective.getStructureId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(SalaryStructureComponent::getSortOrder))
                    .toList();
            BigDecimal flatEarningsBase = mappings.stream()
                    .filter(m -> "EARNING".equalsIgnoreCase(componentType(componentById, m.getComponentId()))
                            && "FLAT".equalsIgnoreCase(componentCalculationType(componentById, m.getComponentId())))
                    .map(m -> m.getAmount() == null ? BigDecimal.ZERO : m.getAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal percentageBase = gross.compareTo(BigDecimal.ZERO) > 0 ? gross : flatEarningsBase;

            for (SalaryStructureComponent mapping : mappings) {
                SalaryComponent component = componentById.get(mapping.getComponentId());
                if (component == null || !component.isActive()) continue;
                BigDecimal value = componentValue(mapping, component, percentageBase);
                if (value.compareTo(BigDecimal.ZERO) == 0) continue;
                breakdown.merge(component.getCode(), value, BigDecimal::add);
                if ("DEDUCTION".equalsIgnoreCase(component.getType())) {
                    deductions = deductions.add(value);
                } else {
                    earnings = earnings.add(value);
                }
            }
            for (PayrollInput input : inputsByEmployee.getOrDefault(employee.getId(), List.of())) {
                SalaryComponent component = componentById.get(input.getComponentId());
                if (component == null || !component.isActive()) continue;
                BigDecimal value = money(input.getAmount());
                breakdown.merge(input.getSource() + "_" + component.getCode(), value, BigDecimal::add);
                if ("DEDUCTION".equalsIgnoreCase(component.getType())) {
                    deductions = deductions.add(value);
                } else {
                    earnings = earnings.add(value);
                }
            }
            BigDecimal grossAmount = money(earnings);
            BigDecimal lossOfPay = calculateLossOfPay(employee.getId(), period, grossAmount, workingDays);
            if (lossOfPay.compareTo(BigDecimal.ZERO) > 0) {
                breakdown.put("LOSS_OF_PAY", lossOfPay);
            }
            BigDecimal totalDeduction = money(deductions.add(lossOfPay));
            BigDecimal netAmount = money(grossAmount.subtract(totalDeduction));

            PayrollLine line = new PayrollLine();
            line.setRunId(savedRun.getId());
            line.setEmployeeId(employee.getId());
            line.setGrossAmount(grossAmount);
            line.setEarnings(grossAmount);
            line.setDeductions(money(deductions));
            line.setNetAmount(netAmount);
            line.setWorkingDays(workingDays);
            line.setPaidDays(Math.max(0, workingDays - (grossAmount.compareTo(BigDecimal.ZERO) > 0 && workingDays > 0
                    ? lossOfPay.multiply(BigDecimal.valueOf(workingDays)).divide(grossAmount, 0, RoundingMode.HALF_UP).intValue() : 0)));
            line.setLossOfPay(lossOfPay);
            line.setComponentBreakdown(breakdownJson(breakdown));
            lineRepository.save(line);

            totalGross = totalGross.add(grossAmount);
            totalDeductions = totalDeductions.add(totalDeduction);
            totalNet = totalNet.add(netAmount);
            count++;
        }

        savedRun.setTotalGross(money(totalGross));
        savedRun.setTotalDeductions(money(totalDeductions));
        savedRun.setTotalNet(money(totalNet));
        savedRun.setEmployeeCount(count);
        PayrollRun result = runRepository.save(savedRun);
        auditService.logCurrent("CALCULATE", "PAYROLL_RUN", result.getId(),
                "Calculated payroll run #" + result.getId() + " for period #" + periodId
                        + ": " + count + " employees, net " + result.getTotalNet());
        return preview(result.getId());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> preview(Long periodId) {
        PayrollRun run = runRepository.findFirstByPeriodIdOrderByRunNumberDesc(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found for period " + periodId));
        return runView(run);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRuns() {
        return runRepository.findAll().stream()
                .sorted(Comparator.comparing(PayrollRun::getId).reversed())
                .map(this::runView)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRun(Long id) {
        return runView(runRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", id)));
    }

    @Transactional
    public PayrollRun approveRun(Long id) {
        PayrollRun run = runRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", id));
        if (!"PREVIEW".equals(run.getStatus())) {
            throw new BusinessException("Only preview payroll runs can be approved");
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        run.setStatus("APPROVED");
        run.setApprovedBy(principal.getId());
        run.setApprovedAt(LocalDateTime.now());
        PayrollRun saved = runRepository.save(run);
        auditService.logStatus("APPROVE", "PAYROLL_RUN", id, "Approved payroll run #" + id);
        notifyUsersWithPermission("PAYROLL.PROCESS", "Payroll run approved",
                "Payroll run #" + id + " was approved and is ready for finalization.", "/payroll/runs/" + id);
        if (run.getCreatedBy() != null) {
            userAccountRepository.findByUsername(run.getCreatedBy()).ifPresent(account ->
                    notificationService.notify(account.getId(), "PAYROLL", "Payroll run approved",
                            "Your payroll run #" + id + " was approved.", "/payroll/runs/" + id));
        }
        return saved;
    }

    @Transactional
    public Map<String, Object> finalizeRun(Long id) {
        PayrollRun run = runRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", id));
        if (!"APPROVED".equals(run.getStatus())) {
            throw new BusinessException("Only approved payroll runs can be finalized");
        }
        PayrollPeriod period = periodRepository.findById(run.getPeriodId())
                .orElseThrow(() -> new ResourceNotFoundException("PayrollPeriod", run.getPeriodId()));
        if ("LOCKED".equals(period.getStatus())) {
            throw new BusinessException("Payroll period is locked");
        }
        List<PayrollLine> lines = lineRepository.findByRunIdOrderByEmployeeIdAsc(id);
        LocalDateTime now = LocalDateTime.now();
        for (PayrollLine line : lines) {
            if (payslipRepository.findByPayrollLineId(line.getId()).isPresent()) continue;
            Payslip payslip = new Payslip();
            payslip.setRunId(run.getId());
            payslip.setPayrollLineId(line.getId());
            payslip.setEmployeeId(line.getEmployeeId());
            payslip.setPeriodYear(period.getYear());
            payslip.setPeriodMonth(period.getMonth());
            payslip.setGrossAmount(line.getGrossAmount());
            payslip.setEarnings(line.getEarnings());
            payslip.setDeductions(line.getDeductions());
            payslip.setNetAmount(line.getNetAmount());
            payslip.setIssuedAt(now);
            payslip.setPublished(true);
            payslip.setDownloadCount(0);
            payslipRepository.save(payslip);
            Long userId = userAccountRepository.findByEmployeeId(line.getEmployeeId()).map(UserAccount::getId).orElse(null);
            notificationService.notify(userId, "PAYROLL", "Payslip published",
                    "Your payslip for " + period.getName() + " is now available.", "/payroll/payslips");
        }
        run.setStatus("FINALIZED");
        runRepository.save(run);
        period.setStatus("FINALIZED");
        period.setFinalizedAt(now);
        periodRepository.save(period);
        auditService.logStatus("FINALIZE", "PAYROLL_RUN", id,
                "Finalized payroll run #" + id + " and published " + lines.size() + " payslips");
        return runView(run);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPayslips() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean viewAll = principal.hasPermission(VIEW_ALL);
        List<Payslip> payslips = viewAll ? payslipRepository.findAll() : payslipRepository.findByEmployeeIdOrderByPeriodYearDescPeriodMonthDesc(principal.getEmployeeId());
        Set<Long> allowed = viewAll ? dataScopeHelper.allowedEmployeeIds(VIEW_ALL) : null;
        return payslips.stream()
                .filter(p -> allowed == null || allowed.contains(p.getEmployeeId()))
                .map(this::payslipView)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPayslip(Long id) {
        Payslip payslip = payslipRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip", id));
        verifyPayslipAccess(payslip);
        String actor = UserDetailsServiceImpl.current().getUsername();
        auditService.logSensitiveAccess(actor, "PAYSLIP", id,
                "grossAmount,earnings,deductions,netAmount,periodYear,periodMonth",
                "Viewed payslip #" + id + " for employee #" + payslip.getEmployeeId());
        return payslipView(payslip);
    }

    @Transactional
    public Map<String, Object> downloadPayslip(Long id) {
        Payslip payslip = payslipRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip", id));
        verifyPayslipAccess(payslip);
        payslip.setDownloadCount(payslip.getDownloadCount() + 1);
        Payslip saved = payslipRepository.save(payslip);
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "PAYSLIP", id,
                "grossAmount,earnings,deductions,netAmount", "Downloaded payslip #" + id);
        return payslipView(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> reports() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PayrollRun run : runRepository.findAll().stream().sorted(Comparator.comparing(PayrollRun::getId).reversed()).toList()) {
            PayrollPeriod period = periodRepository.findById(run.getPeriodId()).orElse(null);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("runId", run.getId());
            row.put("periodId", run.getPeriodId());
            row.put("periodName", period == null ? null : period.getName());
            row.put("year", period == null ? null : period.getYear());
            row.put("month", period == null ? null : period.getMonth());
            row.put("runNumber", run.getRunNumber());
            row.put("status", run.getStatus());
            row.put("employeeCount", run.getEmployeeCount());
            row.put("totalGross", run.getTotalGross());
            row.put("totalDeductions", run.getTotalDeductions());
            row.put("totalNet", run.getTotalNet());
            row.put("calculatedAt", run.getCalculatedAt());
            result.add(row);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportReport() {
        return CsvExporter.csv("payroll-report.csv", reports(),
                col("Run ID", "runId"),
                col("Period", "periodName"),
                col("Year", "year"),
                col("Month", "month"),
                col("Run Number", "runNumber"),
                col("Status", "status"),
                col("Employees", "employeeCount"),
                col("Total Gross", "totalGross"),
                col("Total Deductions", "totalDeductions"),
                col("Total Net", "totalNet"),
                col("Calculated At", "calculatedAt"));
    }

    private void verifyPayslipAccess(Payslip payslip) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.hasPermission(VIEW_ALL)) {
            dataScopeHelper.verifyEmployeeAccess(VIEW_ALL, payslip.getEmployeeId());
            return;
        }
        if (!principal.hasPermission(VIEW_OWN)) {
            throw new org.springframework.security.access.AccessDeniedException("Missing payslip view permission");
        }
        if (!Objects.equals(principal.getEmployeeId(), payslip.getEmployeeId())) {
            throw new org.springframework.security.access.AccessDeniedException("You can only view your own payslips");
        }
    }

    private Map<String, Object> runView(PayrollRun run) {
        Map<String, Object> view = toView(run);
        view.put("lines", lineRepository.findByRunIdOrderByEmployeeIdAsc(run.getId()).stream().map(this::toView).toList());
        periodRepository.findById(run.getPeriodId()).ifPresent(p -> view.put("period", p));
        return view;
    }

    private Map<String, Object> payslipView(Payslip payslip) {
        Map<String, Object> view = toView(payslip);
        employeeRepository.findById(payslip.getEmployeeId()).ifPresent(e -> {
            view.put("employeeName", e.getFullName());
            view.put("employeeCode", e.getEmployeeCode());
        });
        return view;
    }

    private BigDecimal calculateLossOfPay(Long employeeId, PayrollPeriod period, BigDecimal gross, int workingDays) {
        try {
            List<AttendanceRecord> records = attendanceRecordRepository
                    .findByEmployeeIdAndAttendanceDateBetween(employeeId, period.getStartDate(), period.getEndDate());
            long absentDays = records.stream()
                    .filter(r -> ABSENT_STATUSES.contains(r.getStatus() == null ? "" : r.getStatus().toUpperCase(Locale.ROOT)))
                    .count();
            if (absentDays == 0 || workingDays == 0 || gross.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
            return money(gross.divide(BigDecimal.valueOf(workingDays), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(absentDays)));
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private static int countWorkingDays(LocalDate start, LocalDate end) {
        int days = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) days++;
        }
        return days;
    }

    private static BigDecimal componentValue(SalaryStructureComponent mapping, SalaryComponent component, BigDecimal base) {
        String calcType = component.getCalculationType() == null ? "FLAT" : component.getCalculationType().toUpperCase(Locale.ROOT);
        if ("PERCENTAGE".equals(calcType)) {
            BigDecimal pct = mapping.getPercentage() != null && mapping.getPercentage().compareTo(BigDecimal.ZERO) != 0
                    ? mapping.getPercentage() : (component.getDefaultValue() == null ? BigDecimal.ZERO : component.getDefaultValue());
            return money(base.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP));
        }
        BigDecimal amount = mapping.getAmount() != null && mapping.getAmount().compareTo(BigDecimal.ZERO) != 0
                ? mapping.getAmount() : (component.getDefaultValue() == null ? BigDecimal.ZERO : component.getDefaultValue());
        return money(amount);
    }

    private static String componentType(Map<Long, SalaryComponent> components, Long componentId) {
        SalaryComponent c = components.get(componentId);
        return c == null || c.getType() == null ? "" : c.getType();
    }

    private static String componentCalculationType(Map<Long, SalaryComponent> components, Long componentId) {
        SalaryComponent c = components.get(componentId);
        return c == null || c.getCalculationType() == null ? "" : c.getCalculationType();
    }

    private static String breakdownJson(Map<String, BigDecimal> breakdown) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, BigDecimal> entry : breakdown.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(entry.getKey().replace("\"", "\\\"")).append("\":").append(entry.getValue());
        }
        return sb.append('}').toString();
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private void notifyUsersWithPermission(String permission, String title, String message, String link) {
        Set<Long> notified = new HashSet<>();
        for (UserRole ur : userRoleRepository.findAll()) {
            if (!ur.isActive()) continue;
            Role role = roleRepository.findById(ur.getRoleId()).orElse(null);
            if (role == null || !role.isActive()) continue;
            boolean hasPermission = rolePermissionRepository.findByRoleId(role.getId()).stream()
                    .map(rp -> permissionRepository.findById(rp.getPermissionId()).orElse(null))
                    .filter(Objects::nonNull)
                    .anyMatch(p -> PermissionMatcher.hasPermission(Set.of(p.getCode()), permission));
            if (hasPermission && notified.add(ur.getUserId())) {
                notificationService.notify(ur.getUserId(), "PAYROLL", title, message, link);
            }
        }
    }

    private Map<String, Object> toView(Object entity) {
        Map<String, Object> view = new LinkedHashMap<>();
        Class<?> current = entity.getClass();
        while (current != null && current != Object.class) {
            for (java.lang.reflect.Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    view.put(field.getName(), field.get(entity));
                } catch (IllegalAccessException ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return view;
    }

    private static Map.Entry<String, Function<Object, Object>> col(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }

    @Getter
    @Setter
    public static class AddInputRequest {
        @NotNull(message = "periodId is required")
        private Long periodId;
        @NotNull(message = "employeeId is required")
        private Long employeeId;
        @NotNull(message = "componentId is required")
        private Long componentId;
        @NotNull(message = "amount is required")
        private BigDecimal amount;
        private String remarks;
        @NotBlank(message = "source is required")
        private String source;
    }
}
