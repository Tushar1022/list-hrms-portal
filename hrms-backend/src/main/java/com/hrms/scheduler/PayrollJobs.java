package com.hrms.scheduler;

import com.hrms.employee.Employee;
import com.hrms.payroll.EmployeeSalary;
import com.hrms.payroll.EmployeeSalaryRepository;
import com.hrms.payroll.PayrollLine;
import com.hrms.payroll.PayrollLineRepository;
import com.hrms.payroll.PayrollPeriod;
import com.hrms.payroll.PayrollPeriodRepository;
import com.hrms.payroll.PayrollRun;
import com.hrms.payroll.PayrollRunRepository;
import com.hrms.payroll.Payslip;
import com.hrms.payroll.PayslipRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PayrollJobs {

    private static final Logger log = LoggerFactory.getLogger("com.hrms.SCHEDULER");
    private static final Set<String> HR_PAYROLL_ROLES = Set.of("ROLE_HR_ADMIN", "ROLE_PAYROLL_ADMIN", "ROLE_ADMIN");

    private final EmployeeSalaryRepository salaryRepo;
    private final PayrollPeriodRepository periodRepo;
    private final PayrollRunRepository runRepo;
    private final PayrollLineRepository lineRepo;
    private final PayslipRepository payslipRepo;
    private final SchedulerSupport support;

    public PayrollJobs(EmployeeSalaryRepository salaryRepo,
                       PayrollPeriodRepository periodRepo,
                       PayrollRunRepository runRepo,
                       PayrollLineRepository lineRepo,
                       PayslipRepository payslipRepo,
                       SchedulerSupport support) {
        this.salaryRepo = salaryRepo;
        this.periodRepo = periodRepo;
        this.runRepo = runRepo;
        this.lineRepo = lineRepo;
        this.payslipRepo = payslipRepo;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public int precheckInputs() {
        LocalDate today = LocalDate.now();
        Map<Long, EmployeeSalary> activeSalaries = salaryRepo.findByStatus("ACTIVE").stream()
                .filter(s -> s.getEffectiveFrom() != null && !s.getEffectiveFrom().isAfter(today))
                .filter(s -> s.getEffectiveTo() == null || !s.getEffectiveTo().isBefore(today))
                .collect(Collectors.toMap(EmployeeSalary::getEmployeeId, Function.identity(), (a, b) -> a));
        List<String> missing = new ArrayList<>();
        for (Employee emp : support.activeEmployees()) {
            if (!activeSalaries.containsKey(emp.getId())) {
                missing.add(emp.getEmployeeCode() + " (" + emp.getFullName() + ")");
            }
        }
        if (!missing.isEmpty()) {
            String detail = SchedulerSupport.truncate(String.join("; ", missing), 850);
            log.warn("PAYROLL_INPUT_PRECHECK missingSalaryCount={} employees={}", missing.size(), detail);
            support.notifyRoles(HR_PAYROLL_ROLES, "PAYROLL", "Payroll input precheck exceptions",
                    missing.size() + " active employee(s) have no effective active salary record: " + detail,
                    "/payroll/salaries");
        }
        return missing.size();
    }

    @Transactional
    public int generateDraftPayslips() {
        int created = 0;
        for (PayrollPeriod period : periodRepo.findAll()) {
            String status = SchedulerSupport.statusOf(period.getStatus());
            if (!"OPEN".equals(status) && !"DRAFT".equals(status)) continue;
            PayrollRun run = runRepo.findFirstByPeriodIdOrderByRunNumberDesc(period.getId()).orElse(null);
            if (run == null) continue;
            String runStatus = SchedulerSupport.statusOf(run.getStatus());
            if ("LOCKED".equals(runStatus) || "FINALIZED".equals(runStatus) || "PAID".equals(runStatus)) continue;
            for (PayrollLine line : lineRepo.findByRunIdOrderByEmployeeIdAsc(run.getId())) {
                if (payslipRepo.findByPayrollLineId(line.getId()).isPresent()) continue;
                Payslip slip = new Payslip();
                slip.setRunId(run.getId());
                slip.setPayrollLineId(line.getId());
                slip.setEmployeeId(line.getEmployeeId());
                slip.setPeriodYear(period.getYear());
                slip.setPeriodMonth(period.getMonth());
                slip.setGrossAmount(SchedulerSupport.nvl(line.getGrossAmount()));
                slip.setEarnings(SchedulerSupport.nvl(line.getEarnings()));
                slip.setDeductions(SchedulerSupport.nvl(line.getDeductions()));
                slip.setNetAmount(SchedulerSupport.nvl(line.getNetAmount()));
                slip.setPublished(false);
                payslipRepo.save(slip);
                created++;
            }
        }
        return created;
    }
}
