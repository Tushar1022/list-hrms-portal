package com.hrms.analytics;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.exitmanagement.ExitRequestRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.organization.Department;
import com.hrms.organization.DepartmentRepository;
import com.hrms.organization.Designation;
import com.hrms.organization.DesignationRepository;
import com.hrms.organization.Location;
import com.hrms.organization.LocationRepository;
import com.hrms.payroll.PayrollPeriod;
import com.hrms.payroll.PayrollPeriodRepository;
import com.hrms.payroll.PayrollRun;
import com.hrms.payroll.PayrollRunRepository;
import com.hrms.payroll.Payslip;
import com.hrms.payroll.PayslipRepository;
import com.hrms.reimbursement.ExpenseCategory;
import com.hrms.reimbursement.ExpenseCategoryRepository;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AnalyticsService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final Set<String> APPROVED_CLAIM_STATUSES = Set.of(
            "APPROVED", "MANAGER_APPROVED", "FINANCE_VERIFIED", "PAID");
    private static final Set<String> INACTIVE_EXIT_STATUSES = Set.of("REJECTED", "CANCELLED", "CANCELED");

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final LocationRepository locationRepository;
    private final ExitRequestRepository exitRequestRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final PayrollPeriodRepository payrollPeriodRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayslipRepository payslipRepository;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final ExpenseCategoryRepository expenseCategoryRepository;
    private final DataScopeHelper dataScopeHelper;

    public AnalyticsService(EmployeeRepository employeeRepository,
                            DepartmentRepository departmentRepository,
                            DesignationRepository designationRepository,
                            LocationRepository locationRepository,
                            ExitRequestRepository exitRequestRepository,
                            LeaveRequestRepository leaveRequestRepository,
                            LeaveTypeRepository leaveTypeRepository,
                            LeaveBalanceRepository leaveBalanceRepository,
                            AttendanceRecordRepository attendanceRecordRepository,
                            PayrollPeriodRepository payrollPeriodRepository,
                            PayrollRunRepository payrollRunRepository,
                            PayslipRepository payslipRepository,
                            ExpenseClaimRepository expenseClaimRepository,
                            ExpenseCategoryRepository expenseCategoryRepository,
                            DataScopeHelper dataScopeHelper) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.locationRepository = locationRepository;
        this.exitRequestRepository = exitRequestRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.payrollPeriodRepository = payrollPeriodRepository;
        this.payrollRunRepository = payrollRunRepository;
        this.payslipRepository = payslipRepository;
        this.expenseClaimRepository = expenseClaimRepository;
        this.expenseCategoryRepository = expenseCategoryRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    public Map<String, Object> headcount() {
        LocalDate today = LocalDate.now();
        Set<Long> scope = scopedIds("EMPLOYEE.VIEW.OWN");

        Map<Long, String> deptNames = new HashMap<>();
        for (Department d : departmentRepository.findAll()) deptNames.put(d.getId(), d.getName());
        Map<Long, String> locNames = new HashMap<>();
        for (Location l : locationRepository.findAll()) locNames.put(l.getId(), l.getName());
        Map<Long, String> desNames = new HashMap<>();
        for (Designation d : designationRepository.findAll()) desNames.put(d.getId(), d.getName());

        List<Employee> active = new ArrayList<>();
        long totalInScope = 0;
        for (Employee e : employeeRepository.findAll()) {
            if (!inScope(scope, e.getId())) continue;
            totalInScope++;
            String st = e.getEmploymentStatus() == null ? "" : e.getEmploymentStatus().toUpperCase(Locale.ROOT);
            if (e.isActive() && !st.equals("EXITED") && !st.equals("TERMINATED")) {
                active.add(e);
            }
        }

        Map<String, Long> byDepartment = new TreeMap<>();
        Map<String, Long> byLocation = new TreeMap<>();
        Map<String, Long> byDesignation = new TreeMap<>();
        Map<String, Long> byEmploymentType = new TreeMap<>();
        Map<String, Long> byStatus = new TreeMap<>();
        Map<String, Long> byGender = new TreeMap<>();

        long tenureDaysSum = 0;
        long tenureCount = 0;
        long join30 = 0;
        long join90 = 0;
        Map<String, Long> joinByMonth = last12MonthKeys();

        for (Employee e : active) {
            increment(byDepartment, e.getDepartmentId() != null && deptNames.containsKey(e.getDepartmentId())
                    ? deptNames.get(e.getDepartmentId()) : "Unassigned");
            increment(byLocation, e.getLocationId() != null && locNames.containsKey(e.getLocationId())
                    ? locNames.get(e.getLocationId()) : "Unassigned");
            increment(byDesignation, e.getDesignationId() != null && desNames.containsKey(e.getDesignationId())
                    ? desNames.get(e.getDesignationId()) : "Unassigned");
            increment(byEmploymentType, upperOr(e.getEmploymentType(), "UNSPECIFIED"));
            increment(byStatus, upperOr(e.getEmploymentStatus(), "ACTIVE"));
            increment(byGender, upperOr(e.getGender(), "UNSPECIFIED"));

            if (e.getJoiningDate() != null) {
                long days = Math.max(0, ChronoUnit.DAYS.between(e.getJoiningDate(), today));
                tenureDaysSum += days;
                tenureCount++;
                if (!e.getJoiningDate().isBefore(today.minusDays(30)) && !e.getJoiningDate().isAfter(today)) join30++;
                if (!e.getJoiningDate().isBefore(today.minusDays(90)) && !e.getJoiningDate().isAfter(today)) join90++;
                if (!e.getJoiningDate().isBefore(today.minusMonths(11).withDayOfMonth(1))) {
                    String key = e.getJoiningDate().format(MONTH_FMT);
                    if (joinByMonth.containsKey(key)) joinByMonth.merge(key, 1L, Long::sum);
                }
            }
        }

        LocalDate attritionFrom = today.minusMonths(11).withDayOfMonth(1);
        Map<String, Long> attritionByMonth = last12MonthKeys();
        long attritionTotal = 0;
        for (ExitRequest x : exitRequestRepository.findAll()) {
            if (!inScope(scope, x.getEmployeeId())) continue;
            if (x.getLastWorkingDate() == null || x.getLastWorkingDate().isBefore(attritionFrom)
                    || x.getLastWorkingDate().isAfter(today)) continue;
            String st = x.getStatus() == null ? "" : x.getStatus().toUpperCase(Locale.ROOT);
            if (INACTIVE_EXIT_STATUSES.contains(st)) continue;
            attritionTotal++;
            String key = x.getLastWorkingDate().format(MONTH_FMT);
            if (attritionByMonth.containsKey(key)) attritionByMonth.merge(key, 1L, Long::sum);
        }

        double avgDays = tenureCount > 0 ? (double) tenureDaysSum / tenureCount : 0.0;
        double attritionRate = active.isEmpty() ? 0.0 : (attritionTotal * 100.0 / active.size());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalEmployees", (long) active.size());
        m.put("activeEmployees", (long) active.size());
        m.put("totalActiveEmployees", (long) active.size());
        m.put("totalRecordsInScope", totalInScope);
        m.put("byDepartment", byDepartment);
        m.put("byLocation", byLocation);
        m.put("byDesignation", byDesignation);
        m.put("byEmploymentType", byEmploymentType);
        m.put("byStatus", byStatus);
        m.put("byGender", byGender);
        m.put("averageTenureDays", round2(avgDays));
        m.put("averageTenureMonths", round2(avgDays / 30.4375));
        m.put("averageTenureYears", round2(avgDays / 365.25));
        m.put("newJoinersLast30Days", join30);
        m.put("newJoinersLast90Days", join90);
        m.put("joinersByMonth", joinByMonth);
        m.put("attritionLast12Months", attritionTotal);
        m.put("attritionByMonth", attritionByMonth);
        m.put("attritionRate", round2(attritionRate));
        return m;
    }

    public Map<String, Object> leave() {
        Set<Long> scope = scopedIds("LEAVE.VIEW.OWN");
        Map<Long, String> typeNames = new HashMap<>();
        for (LeaveType t : leaveTypeRepository.findAll()) typeNames.put(t.getId(), t.getName());
        Map<Long, Employee> employees = employeeMap();

        Map<String, Long> byType = new TreeMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        byStatus.put("PENDING", 0L);
        byStatus.put("APPROVED", 0L);
        byStatus.put("REJECTED", 0L);
        byStatus.put("CANCELLED", 0L);
        Map<String, Long> byMonth = last12MonthKeys();
        Map<String, BigDecimal> daysByMonth = new LinkedHashMap<>();
        for (String k : byMonth.keySet()) daysByMonth.put(k, BigDecimal.ZERO);

        long totalRequests = 0;
        BigDecimal totalDays = BigDecimal.ZERO;

        for (LeaveRequest r : leaveRequestRepository.findAll()) {
            if (!inScope(scope, r.getEmployeeId())) continue;
            totalRequests++;
            String st = upperOr(r.getStatus(), "PENDING");
            byStatus.merge(st, 1L, Long::sum);
            increment(byType, r.getLeaveTypeId() != null && typeNames.containsKey(r.getLeaveTypeId())
                    ? typeNames.get(r.getLeaveTypeId()) : "Unknown");
            BigDecimal d = nz(r.getDays());
            totalDays = totalDays.add(d);
            if (r.getStartDate() != null) {
                String key = r.getStartDate().format(MONTH_FMT);
                if (byMonth.containsKey(key)) {
                    byMonth.merge(key, 1L, Long::sum);
                    daysByMonth.merge(key, d, BigDecimal::add);
                }
            }
        }

        List<Map<String, Object>> monthlyTrend = new ArrayList<>();
        for (Map.Entry<String, Long> en : byMonth.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", en.getKey());
            row.put("count", en.getValue());
            row.put("days", scale2(daysByMonth.get(en.getKey())));
            monthlyTrend.add(row);
        }

        double avgDays = totalRequests > 0
                ? totalDays.divide(BigDecimal.valueOf(totalRequests), 4, RoundingMode.HALF_UP).doubleValue() : 0.0;

        List<Map<String, Object>> balances = new ArrayList<>();
        for (LeaveBalance b : leaveBalanceRepository.findAll()) {
            if (!inScope(scope, b.getEmployeeId())) continue;
            BigDecimal denom = nz(b.getEntitlement()).add(nz(b.getCarriedForward())).add(nz(b.getAdjusted()));
            if (denom.signum() <= 0) denom = nz(b.getAccrued());
            BigDecimal available = denom.subtract(nz(b.getUsed())).subtract(nz(b.getPending()));
            double utilization = denom.signum() > 0
                    ? nz(b.getUsed()).multiply(BigDecimal.valueOf(100)).divide(denom, 4, RoundingMode.HALF_UP).doubleValue() : 0.0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", b.getEmployeeId());
            row.put("employeeName", employeeName(employees.get(b.getEmployeeId())));
            row.put("leaveTypeId", b.getLeaveTypeId());
            row.put("leaveTypeName", typeNames.getOrDefault(b.getLeaveTypeId(), "Leave"));
            row.put("year", b.getYear());
            row.put("entitlement", scale2(nz(b.getEntitlement())));
            row.put("accrued", scale2(nz(b.getAccrued())));
            row.put("used", scale2(nz(b.getUsed())));
            row.put("pending", scale2(nz(b.getPending())));
            row.put("available", scale2(available));
            row.put("utilizationPercent", round2(utilization));
            balances.add(row);
        }

        List<Map<String, Object>> topBalances = new ArrayList<>(balances);
        topBalances.sort((a, b) -> ((BigDecimal) b.get("used")).compareTo((BigDecimal) a.get("used")));
        List<Map<String, Object>> topUtilization = new ArrayList<>(balances);
        topUtilization.sort((a, b) -> Double.compare(((Number) b.get("utilizationPercent")).doubleValue(),
                ((Number) a.get("utilizationPercent")).doubleValue()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalRequests", totalRequests);
        m.put("pendingRequests", byStatus.get("PENDING"));
        m.put("approvedRequests", byStatus.get("APPROVED"));
        m.put("byType", byType);
        m.put("byStatus", byStatus);
        m.put("byMonth", byMonth);
        m.put("monthlyTrend", monthlyTrend);
        m.put("avgDaysPerRequest", round2(avgDays));
        m.put("averageDaysPerRequest", round2(avgDays));
        m.put("topLeaveBalances", topBalances.size() > 10 ? new ArrayList<>(topBalances.subList(0, 10)) : topBalances);
        m.put("topUtilization", topUtilization.size() > 10 ? new ArrayList<>(topUtilization.subList(0, 10)) : topUtilization);
        return m;
    }

    public Map<String, Object> attendance() {
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(29);
        Set<Long> scope = scopedIds("ATTENDANCE.VIEW.OWN");
        Map<Long, Employee> employees = employeeMap();

        Map<String, Long> byStatus = new TreeMap<>();
        Map<LocalDate, long[]> byWeek = new TreeMap<>();
        Map<Long, long[]> lateByEmployee = new HashMap<>();

        long present = 0, absent = 0, late = 0, leave = 0, halfDay = 0, weekOff = 0, holiday = 0, total = 0;

        for (AttendanceRecord r : attendanceRecordRepository.findByAttendanceDateBetween(from, today)) {
            if (!inScope(scope, r.getEmployeeId())) continue;
            total++;
            String st = upperOr(r.getStatus(), "UNKNOWN");
            byStatus.merge(st, 1L, Long::sum);

            boolean isLate = st.equals("LATE") || r.getLateMinutes() > 0;
            if (st.equals("PRESENT")) present++;
            else if (st.equals("ABSENT")) absent++;
            if (st.equals("LATE")) late++;
            if (st.equals("LEAVE") || st.equals("ON_LEAVE")) leave++;
            if (st.equals("HALF_DAY")) halfDay++;
            if (st.equals("WEEK_OFF") || st.equals("WEEKOFF") || st.equals("WEEKLY_OFF")) weekOff++;
            if (st.equals("HOLIDAY")) holiday++;

            if (r.getAttendanceDate() != null) {
                LocalDate weekStart = r.getAttendanceDate().with(DayOfWeek.MONDAY);
                long[] wk = byWeek.computeIfAbsent(weekStart, k -> new long[5]);
                if (st.equals("PRESENT")) wk[0]++;
                if (st.equals("LATE")) wk[1]++;
                if (st.equals("ABSENT")) wk[2]++;
                if (st.equals("LEAVE") || st.equals("ON_LEAVE")) wk[3]++;
                wk[4]++;
            }

            if (isLate && r.getEmployeeId() != null) {
                long[] le = lateByEmployee.computeIfAbsent(r.getEmployeeId(), k -> new long[2]);
                le[0]++;
                le[1] += Math.max(0, r.getLateMinutes());
            }
        }

        if (late == 0) {
            for (long[] le : lateByEmployee.values()) late += le[0];
        }

        long nonWorking = weekOff + holiday;
        long denom = total - nonWorking;
        double rate = denom > 0 ? ((double) (present + late) * 100.0 / denom) : 0.0;

        List<Map<String, Object>> weeklyTrend = new ArrayList<>();
        Map<String, Double> attendanceRateByWeek = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, long[]> en : byWeek.entrySet()) {
            long[] wk = en.getValue();
            double wRate = wk[4] > 0 ? (double) (wk[0] + wk[1]) * 100.0 / wk[4] : 0.0;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("weekStart", en.getKey());
            row.put("week", en.getKey().format(DateTimeFormatter.ISO_LOCAL_DATE));
            row.put("present", wk[0]);
            row.put("late", wk[1]);
            row.put("absent", wk[2]);
            row.put("leave", wk[3]);
            row.put("total", wk[4]);
            row.put("attendanceRate", round2(wRate));
            weeklyTrend.add(row);
            attendanceRateByWeek.put(row.get("week").toString(), round2(wRate));
        }

        List<Map.Entry<Long, long[]>> lateEntries = new ArrayList<>(lateByEmployee.entrySet());
        lateEntries.sort((a, b) -> {
            int c = Long.compare(b.getValue()[0], a.getValue()[0]);
            return c != 0 ? c : Long.compare(b.getValue()[1], a.getValue()[1]);
        });
        List<Map<String, Object>> topLateEmployees = new ArrayList<>();
        for (int i = 0; i < Math.min(10, lateEntries.size()); i++) {
            Map.Entry<Long, long[]> en = lateEntries.get(i);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", en.getKey());
            row.put("employeeName", employeeName(employees.get(en.getKey())));
            row.put("lateCount", en.getValue()[0]);
            row.put("totalLateMinutes", en.getValue()[1]);
            topLateEmployees.add(row);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", from);
        m.put("to", today);
        m.put("totalRecords", total);
        m.put("present", present);
        m.put("presentCount", present);
        m.put("absent", absent);
        m.put("absentCount", absent);
        m.put("late", late);
        m.put("lateCount", late);
        m.put("leave", leave);
        m.put("leaveCount", leave);
        m.put("halfDay", halfDay);
        m.put("weekOff", weekOff);
        m.put("holiday", holiday);
        m.put("byStatus", byStatus);
        m.put("attendanceRate", round2(rate));
        m.put("attendanceRatePercent", round2(rate));
        m.put("weeklyTrend", weeklyTrend);
        m.put("attendanceRateByWeek", attendanceRateByWeek);
        m.put("topLateEmployees", topLateEmployees);
        return m;
    }

    public Map<String, Object> payroll() {
        Set<Long> payScope = scopedIds("PAYROLL.VIEW.OWN");
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean canViewAll = principal.hasPermission("PAYROLL.VIEW.ALL");
        Set<Long> effectiveScope = canViewAll ? null : payScope;

        List<PayrollPeriod> periods = new ArrayList<>(payrollPeriodRepository.findAll());
        periods.sort(Comparator.comparingInt(PayrollPeriod::getYear)
                .thenComparingInt(PayrollPeriod::getMonth).reversed());

        Map<Long, PayrollRun> latestRunByPeriod = new HashMap<>();
        Map<Long, List<Payslip>> slipsByRun = new HashMap<>();
        for (PayrollRun r : payrollRunRepository.findAll()) {
            PayrollRun prev = latestRunByPeriod.get(r.getPeriodId());
            if (prev == null || r.getRunNumber() > prev.getRunNumber()) {
                latestRunByPeriod.put(r.getPeriodId(), r);
            }
        }
        for (Payslip s : payslipRepository.findAll()) {
            if (s.getRunId() == null) continue;
            slipsByRun.computeIfAbsent(s.getRunId(), k -> new ArrayList<>()).add(s);
        }

        List<Map<String, Object>> monthlyTrend = new ArrayList<>();
        List<PayrollPeriod> recent = periods.size() > 6 ? periods.subList(0, 6) : periods;
        for (int i = recent.size() - 1; i >= 0; i--) {
            PayrollPeriod p = recent.get(i);
            PayrollRun run = latestRunByPeriod.get(p.getId());
            List<Payslip> runSlips = run != null ? slipsByRun.getOrDefault(run.getId(), List.of()) : List.of();

            BigDecimal gross, net, deductions;
            long empCount;
            if (effectiveScope == null) {
                if (run != null) {
                    gross = sumSlips(runSlips, true, null, false);
                    net = sumSlips(runSlips, false, null, true);
                    deductions = sumSlipsDeductions(runSlips);
                    if (gross.signum() == 0 && run.getTotalGross() != null) gross = run.getTotalGross();
                    if (net.signum() == 0 && run.getTotalNet() != null) net = run.getTotalNet();
                    if (deductions.signum() == 0 && run.getTotalDeductions() != null) deductions = run.getTotalDeductions();
                    empCount = run.getEmployeeCount() > 0 ? run.getEmployeeCount() : runSlips.size();
                } else {
                    gross = BigDecimal.ZERO;
                    net = BigDecimal.ZERO;
                    deductions = BigDecimal.ZERO;
                    empCount = 0;
                }
            } else {
                gross = BigDecimal.ZERO;
                net = BigDecimal.ZERO;
                deductions = BigDecimal.ZERO;
                long cnt = 0;
                for (Payslip s : runSlips) {
                    if (!inScope(effectiveScope, s.getEmployeeId())) continue;
                    cnt++;
                    gross = gross.add(nz(s.getGrossAmount()));
                    net = net.add(nz(s.getNetAmount()));
                    deductions = deductions.add(nz(s.getDeductions()));
                }
                empCount = cnt;
            }

            String periodName = p.getName() != null && !p.getName().isBlank()
                    ? p.getName() : String.format("%04d-%02d", p.getYear(), p.getMonth());
            String monthKey = String.format("%04d-%02d", p.getYear(), p.getMonth());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("runId", run != null ? run.getId() : null);
            row.put("periodId", p.getId());
            row.put("periodName", periodName);
            row.put("year", p.getYear());
            row.put("month", p.getMonth());
            row.put("monthKey", monthKey);
            row.put("status", run != null ? run.getStatus() : p.getStatus());
            row.put("gross", scale2(gross));
            row.put("net", scale2(net));
            row.put("deductions", scale2(deductions));
            row.put("totalGross", scale2(gross));
            row.put("totalNet", scale2(net));
            row.put("totalDeductions", scale2(deductions));
            row.put("employeeCount", empCount);
            monthlyTrend.add(row);
        }

        Map<Long, Employee> employees = employeeMap();
        Map<Long, Department> depts = new HashMap<>();
        for (Department d : departmentRepository.findAll()) depts.put(d.getId(), d);

        Map<Long, BigDecimal> grossByDeptId = new TreeMap<>();
        Map<Long, BigDecimal> netByDeptId = new TreeMap<>();
        Map<Long, BigDecimal> dedByDeptId = new TreeMap<>();
        Map<Long, Set<Long>> empByDeptId = new TreeMap<>();

        if (!periods.isEmpty()) {
            PayrollRun latestRun = latestRunByPeriod.get(periods.get(0).getId());
            if (latestRun != null) {
                for (Payslip s : slipsByRun.getOrDefault(latestRun.getId(), List.of())) {
                    if (!inScope(effectiveScope, s.getEmployeeId())) continue;
                    Employee emp = employees.get(s.getEmployeeId());
                    Long deptId = emp != null ? emp.getDepartmentId() : null;
                    Long key = deptId != null ? deptId : -1L;
                    grossByDeptId.merge(key, nz(s.getGrossAmount()), BigDecimal::add);
                    netByDeptId.merge(key, nz(s.getNetAmount()), BigDecimal::add);
                    dedByDeptId.merge(key, nz(s.getDeductions()), BigDecimal::add);
                    if (s.getEmployeeId() != null) empByDeptId.computeIfAbsent(key, k -> new HashSet<>()).add(s.getEmployeeId());
                }
            }
        }

        Map<String, BigDecimal> costByDepartment = new LinkedHashMap<>();
        List<Map<String, Object>> departmentCosts = new ArrayList<>();
        List<Map.Entry<Long, BigDecimal>> sortedDept = new ArrayList<>(grossByDeptId.entrySet());
        sortedDept.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        for (Map.Entry<Long, BigDecimal> en : sortedDept) {
            Long key = en.getKey();
            Long deptId = key == -1L ? null : key;
            String name = deptId != null && depts.get(deptId) != null ? depts.get(deptId).getName() : "Unassigned";
            costByDepartment.put(name, scale2(en.getValue()));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("departmentId", deptId);
            row.put("department", name);
            row.put("gross", scale2(en.getValue()));
            row.put("net", scale2(netByDeptId.getOrDefault(key, BigDecimal.ZERO)));
            row.put("deductions", scale2(dedByDeptId.getOrDefault(key, BigDecimal.ZERO)));
            row.put("employeeCount", empByDeptId.getOrDefault(key, Set.of()).size());
            departmentCosts.add(row);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currency", "INR");
        m.put("canViewAllPayroll", effectiveScope == null);
        m.put("canViewIndividualSalary", canViewAll);
        m.put("periodCount", (long) periods.size());
        m.put("monthlyTrend", monthlyTrend);
        m.put("trend", monthlyTrend);
        m.put("costByDepartment", costByDepartment);
        m.put("departmentCosts", departmentCosts);
        return m;
    }

    public Map<String, Object> reimbursement() {
        Set<Long> scope = scopedIds("REIMBURSEMENT.VIEW.OWN");
        Map<Long, String> categoryNames = new HashMap<>();
        for (ExpenseCategory c : expenseCategoryRepository.findAll()) categoryNames.put(c.getId(), c.getName());

        Map<String, Long> byCategory = new TreeMap<>();
        Map<String, BigDecimal> amountByCategory = new TreeMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, BigDecimal> amountByStatus = new TreeMap<>();
        for (String st : List.of("DRAFT", "SUBMITTED", "APPROVED", "MANAGER_APPROVED", "FINANCE_VERIFIED", "PAID", "REJECTED")) {
            byStatus.put(st, 0L);
        }

        YearMonth startMonth = YearMonth.now().minusMonths(11);
        Map<String, long[]> countByMonth = new TreeMap<>();
        Map<String, BigDecimal> claimedByMonth = new TreeMap<>();
        Map<String, BigDecimal> approvedByMonth = new TreeMap<>();
        Map<String, BigDecimal> paidByMonth = new TreeMap<>();
        for (int i = 0; i < 12; i++) {
            String k = startMonth.plusMonths(i).toString();
            countByMonth.put(k, new long[1]);
            claimedByMonth.put(k, BigDecimal.ZERO);
            approvedByMonth.put(k, BigDecimal.ZERO);
            paidByMonth.put(k, BigDecimal.ZERO);
        }

        long totalClaims = 0, approvedCount = 0, paidCount = 0;
        BigDecimal totalClaimed = BigDecimal.ZERO, totalApproved = BigDecimal.ZERO, totalPaid = BigDecimal.ZERO;

        for (ExpenseClaim c : expenseClaimRepository.findAll()) {
            if (!inScope(scope, c.getEmployeeId())) continue;
            totalClaims++;
            String st = upperOr(c.getStatus(), "DRAFT");
            String cat = c.getCategoryId() != null && categoryNames.containsKey(c.getCategoryId())
                    ? categoryNames.get(c.getCategoryId()) : "Uncategorized";
            BigDecimal amt = nz(c.getTotalAmount());

            byCategory.merge(cat, 1L, Long::sum);
            amountByCategory.merge(cat, amt, BigDecimal::add);
            byStatus.merge(st, 1L, Long::sum);
            amountByStatus.merge(st, amt, BigDecimal::add);
            totalClaimed = totalClaimed.add(amt);

            boolean approved = APPROVED_CLAIM_STATUSES.contains(st);
            boolean paid = st.equals("PAID");
            if (approved) {
                approvedCount++;
                totalApproved = totalApproved.add(amt);
            }
            if (paid) {
                paidCount++;
                totalPaid = totalPaid.add(amt);
            }

            if (c.getClaimDate() != null) {
                String mk = YearMonth.from(c.getClaimDate()).toString();
                if (countByMonth.containsKey(mk)) {
                    countByMonth.get(mk)[0]++;
                    claimedByMonth.merge(mk, amt, BigDecimal::add);
                    if (approved) approvedByMonth.merge(mk, amt, BigDecimal::add);
                    if (paid) paidByMonth.merge(mk, amt, BigDecimal::add);
                }
            }
        }

        List<Map<String, Object>> monthlyTrend = new ArrayList<>();
        for (String mk : countByMonth.keySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", mk);
            row.put("count", countByMonth.get(mk)[0]);
            row.put("claimed", scale2(claimedByMonth.get(mk)));
            row.put("approved", scale2(approvedByMonth.get(mk)));
            row.put("paid", scale2(paidByMonth.get(mk)));
            monthlyTrend.add(row);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalClaims", totalClaims);
        m.put("approvedCount", approvedCount);
        m.put("paidCount", paidCount);
        m.put("byCategory", byCategory);
        m.put("amountByCategory", amountByCategory);
        m.put("byStatus", byStatus);
        m.put("amountByStatus", amountByStatus);
        m.put("totalClaimed", scale2(totalClaimed));
        m.put("totalApproved", scale2(totalApproved));
        m.put("totalPaid", scale2(totalPaid));
        m.put("monthlyTrend", monthlyTrend);
        return m;
    }

    public Map<String, Object> overview() {
        Map<String, Object> hc = headcount();
        Map<String, Object> lv = leave();
        Map<String, Object> at = attendance();
        Map<String, Object> pr = payroll();
        Map<String, Object> rm = reimbursement();

        BigDecimal latestGross = BigDecimal.ZERO;
        List<?> trend = (List<?>) pr.get("monthlyTrend");
        if (trend != null && !trend.isEmpty() && trend.get(trend.size() - 1) instanceof Map<?, ?> last) {
            Object g = last.get("gross");
            if (g instanceof BigDecimal bd) latestGross = bd;
        }

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("activeEmployees", hc.get("activeEmployees"));
        kpis.put("totalEmployees", hc.get("totalEmployees"));
        kpis.put("newJoinersLast30Days", hc.get("newJoinersLast30Days"));
        kpis.put("attritionLast12Months", hc.get("attritionLast12Months"));
        kpis.put("attritionRate", hc.get("attritionRate"));
        kpis.put("pendingLeaveRequests", lv.get("pendingRequests"));
        kpis.put("avgLeaveDays", lv.get("avgDaysPerRequest"));
        kpis.put("attendanceRate30Days", at.get("attendanceRate"));
        kpis.put("lateCount30Days", at.get("lateCount"));
        kpis.put("totalClaims", rm.get("totalClaims"));
        kpis.put("totalClaimed", rm.get("totalClaimed"));
        kpis.put("totalApproved", rm.get("totalApproved"));
        kpis.put("totalPaid", rm.get("totalPaid"));
        kpis.put("payrollGrossLatest", latestGross);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("generatedAt", LocalDateTime.now());
        m.put("kpis", kpis);
        m.put("headcount", hc);
        m.put("leave", lv);
        m.put("attendance", at);
        m.put("payroll", pr);
        m.put("reimbursement", rm);
        return m;
    }

    private BigDecimal sumSlips(List<Payslip> slips, boolean gross, Set<Long> scope, boolean net) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Payslip s : slips) {
            if (!inScope(scope, s.getEmployeeId())) continue;
            sum = sum.add(nz(gross ? s.getGrossAmount() : (net ? s.getNetAmount() : s.getDeductions())));
        }
        return sum;
    }

    private BigDecimal sumSlipsDeductions(List<Payslip> slips) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Payslip s : slips) sum = sum.add(nz(s.getDeductions()));
        return sum;
    }

    private Set<Long> scopedIds(String permissionCode) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(permissionCode);
        if (allowed == null) return null;
        Set<Long> result = new HashSet<>(allowed);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.getEmployeeId() != null) result.add(principal.getEmployeeId());
        return result;
    }

    private boolean inScope(Set<Long> allowed, Long employeeId) {
        return allowed == null || (employeeId != null && allowed.contains(employeeId));
    }

    private Map<Long, Employee> employeeMap() {
        Map<Long, Employee> map = new HashMap<>();
        for (Employee e : employeeRepository.findAll()) map.put(e.getId(), e);
        return map;
    }

    private Map<String, Long> last12MonthKeys() {
        Map<String, Long> map = new LinkedHashMap<>();
        YearMonth start = YearMonth.now().minusMonths(11);
        for (int i = 0; i < 12; i++) {
            map.put(start.plusMonths(i).format(MONTH_FMT), 0L);
        }
        return map;
    }

    private void increment(Map<String, Long> map, String key) {
        map.merge(key, 1L, Long::sum);
    }

    private String employeeName(Employee e) {
        if (e == null) return "Employee";
        if (e.getFullName() != null && !e.getFullName().isBlank()) return e.getFullName().trim();
        String n = ((e.getFirstName() != null ? e.getFirstName() : "") + " "
                + (e.getLastName() != null ? e.getLastName() : "")).trim();
        if (!n.isEmpty()) return n;
        return e.getEmployeeCode() != null ? e.getEmployeeCode() : "Employee #" + e.getId();
    }

    private String upperOr(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim().toUpperCase(Locale.ROOT);
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private BigDecimal scale2(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    private double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
