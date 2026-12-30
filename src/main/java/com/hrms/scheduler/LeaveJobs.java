package com.hrms.scheduler;

import com.hrms.employee.Employee;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveBalanceService;
import com.hrms.leave.LeaveLedger;
import com.hrms.leave.LeaveLedgerRepository;
import com.hrms.leave.LeavePolicy;
import com.hrms.leave.LeavePolicyRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LeaveJobs {

    private static final BigDecimal TWO = new BigDecimal("0.00");

    private final LeaveBalanceRepository balanceRepo;
    private final LeaveBalanceService balanceService;
    private final LeaveTypeRepository leaveTypeRepo;
    private final LeavePolicyRepository policyRepo;
    private final LeaveRequestRepository leaveRequestRepo;
    private final LeaveLedgerRepository ledgerRepo;
    private final SchedulerSupport support;

    @Value("${app.scheduler.leave-lapse.after-months:12}")
    private int lapseAfterMonths = 12;

    public LeaveJobs(LeaveBalanceRepository balanceRepo,
                     LeaveBalanceService balanceService,
                     LeaveTypeRepository leaveTypeRepo,
                     LeavePolicyRepository policyRepo,
                     LeaveRequestRepository leaveRequestRepo,
                     LeaveLedgerRepository ledgerRepo,
                     SchedulerSupport support) {
        this.balanceRepo = balanceRepo;
        this.balanceService = balanceService;
        this.leaveTypeRepo = leaveTypeRepo;
        this.policyRepo = policyRepo;
        this.leaveRequestRepo = leaveRequestRepo;
        this.ledgerRepo = ledgerRepo;
        this.support = support;
    }

    @Transactional
    public int accrueMonthly() {
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        YearMonth currentMonth = YearMonth.from(now);
        LocalDate accrualDate = currentMonth.atDay(1);
        List<LeaveType> types = leaveTypeRepo.findAll().stream()
                .filter(LeaveType::isActive)
                .filter(t -> t.getAccrualRatePerMonth() != null
                        && t.getAccrualRatePerMonth().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        if (types.isEmpty()) return 0;
        Map<Long, List<LeavePolicy>> policiesByType = new HashMap<>();
        for (LeaveType type : types) {
            policiesByType.put(type.getId(), policyRepo.findByLeaveTypeId(type.getId()).stream()
                    .filter(LeavePolicy::isActive).toList());
        }
        int accrued = 0;
        for (Employee employee : support.activeEmployees()) {
            for (LeaveType type : types) {
                LeavePolicy policy = resolvePolicy(policiesByType.get(type.getId()), employee.getEmploymentType());
                if (policy != null && policy.getMinServiceMonths() > 0 && employee.getJoiningDate() != null) {
                    LocalDate eligibleFrom = accrualDate.minusMonths(policy.getMinServiceMonths());
                    if (employee.getJoiningDate().isAfter(eligibleFrom)) continue;
                }
                LeaveBalance balance = balanceService.getOrCreateBalance(employee.getId(), type.getId(), year);
                boolean alreadyAccrued = ledgerRepo
                        .findByEmployeeIdAndLeaveTypeIdAndYearOrderByTransactionDateDescIdDesc(
                                employee.getId(), type.getId(), year).stream()
                        .anyMatch(l -> "ACCRUAL".equalsIgnoreCase(l.getTransactionType())
                                && l.getTransactionDate() != null
                                && YearMonth.from(l.getTransactionDate()).equals(currentMonth));
                if (alreadyAccrued) continue;

                BigDecimal rate = SchedulerSupport.normalize(type.getAccrualRatePerMonth());
                balance.setAccrued(SchedulerSupport.normalize(SchedulerSupport.nvl(balance.getAccrued()).add(rate)));
                balanceRepo.save(balance);
                recordLedger(employee.getId(), type.getId(), year, now, "ACCRUAL", rate,
                        "Monthly leave accrual for " + currentMonth);
                accrued++;
            }
        }
        return accrued;
    }

    @Transactional
    public int carryForwardYearEnd() {
        int year = LocalDate.now().getYear();
        return balanceService.carryForwardYear(year - 1, year);
    }

    @Transactional
    public int lapseExpiredBalances() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        int horizon = Math.max(1, lapseAfterMonths);
        List<LeaveType> types = leaveTypeRepo.findAll().stream().filter(LeaveType::isActive).toList();
        Map<Long, LeaveType> typeMap = new HashMap<>();
        for (LeaveType type : types) typeMap.put(type.getId(), type);
        int lapsed = 0;

        for (LeaveBalance balance : balanceRepo.findAll()) {
            LeaveType type = typeMap.get(balance.getLeaveTypeId());
            if (type == null) continue;
            List<LeavePolicy> policies = policyRepo.findByLeaveTypeId(type.getId()).stream()
                    .filter(LeavePolicy::isActive).toList();
            if (policies.stream().anyMatch(p -> p.getDescription() != null
                    && p.getDescription().toUpperCase(java.util.Locale.ROOT).contains("NO_LAPSE"))) {
                continue;
            }
            BigDecimal carried = SchedulerSupport.nvl(balance.getCarriedForward());
            if (carried.compareTo(TWO) <= 0) continue;

            if (balance.getYear() < year) {
                LocalDate lapseDate = LocalDate.of(balance.getYear() + 1, 1, 1).plusMonths(horizon);
                if (today.isBefore(lapseDate)) continue;
                BigDecimal available = balanceService.available(balance);
                BigDecimal amount = carried.min(available.max(BigDecimal.ZERO));
                if (amount.compareTo(TWO) <= 0) continue;
                balance.setCarriedForward(SchedulerSupport.normalize(carried.subtract(amount)));
                balanceRepo.save(balance);
                recordLedger(balance.getEmployeeId(), balance.getLeaveTypeId(), balance.getYear(),
                        today, "LAPSE", amount.negate(), "Lapsed expired carry-forward from " + balance.getYear());
                lapsed++;
            } else if (balance.getYear() == year && type.getCarryForwardMaxDays() > 0) {
                BigDecimal cap = BigDecimal.valueOf(type.getCarryForwardMaxDays());
                if (carried.compareTo(cap) > 0) {
                    BigDecimal excess = carried.subtract(cap);
                    balance.setCarriedForward(SchedulerSupport.normalize(cap));
                    balanceRepo.save(balance);
                    recordLedger(balance.getEmployeeId(), balance.getLeaveTypeId(), year,
                            today, "LAPSE", excess.negate(), "Capped carry-forward to policy maximum " + cap);
                    lapsed++;
                }
            }
        }
        return lapsed;
    }

    @Transactional
    public int reconcileBalances() {
        Map<BalanceKey, BigDecimal> usedByKey = new HashMap<>();
        Map<BalanceKey, BigDecimal> pendingByKey = new HashMap<>();
        for (LeaveRequest request : leaveRequestRepo.findAll()) {
            if (request.getStartDate() == null || request.getLeaveTypeId() == null || request.getDays() == null) continue;
            String status = SchedulerSupport.statusOf(request.getStatus());
            if (!"APPROVED".equals(status) && !"PENDING".equals(status)) continue;
            BalanceKey key = new BalanceKey(request.getEmployeeId(), request.getLeaveTypeId(),
                    request.getStartDate().getYear());
            Map<BalanceKey, BigDecimal> target = "APPROVED".equals(status) ? usedByKey : pendingByKey;
            target.merge(key, SchedulerSupport.normalize(request.getDays()), BigDecimal::add);
        }
        int corrected = 0;
        for (LeaveBalance balance : balanceRepo.findAll()) {
            BalanceKey key = new BalanceKey(balance.getEmployeeId(), balance.getLeaveTypeId(), balance.getYear());
            BigDecimal expectedUsed = usedByKey.getOrDefault(key, TWO);
            BigDecimal expectedPending = pendingByKey.getOrDefault(key, TWO);
            BigDecimal actualUsed = SchedulerSupport.normalize(balance.getUsed());
            BigDecimal actualPending = SchedulerSupport.normalize(balance.getPending());
            boolean changed = false;
            if (actualUsed.compareTo(expectedUsed) != 0) {
                balance.setUsed(expectedUsed);
                changed = true;
            }
            if (actualPending.compareTo(expectedPending) != 0) {
                balance.setPending(expectedPending);
                changed = true;
            }
            if (changed) {
                balanceRepo.save(balance);
                recordLedger(balance.getEmployeeId(), balance.getLeaveTypeId(), balance.getYear(),
                        LocalDate.now(), "RECONCILE", expectedUsed.subtract(actualUsed)
                                .add(expectedPending.subtract(actualPending)),
                        "Reconciled used/pending from leave requests");
                corrected++;
            }
        }
        return corrected;
    }

    private LeavePolicy resolvePolicy(List<LeavePolicy> policies, String employmentType) {
        if (policies == null || policies.isEmpty()) return null;
        return policies.stream()
                .filter(p -> employmentType != null && employmentType.equalsIgnoreCase(p.getEmploymentType()))
                .findFirst()
                .or(() -> policies.stream()
                        .filter(p -> p.getEmploymentType() == null || p.getEmploymentType().isBlank())
                        .findFirst())
                .orElse(null);
    }

    private void recordLedger(Long employeeId, Long leaveTypeId, int year, LocalDate date,
                              String type, BigDecimal days, String remarks) {
        LeaveLedger ledger = new LeaveLedger();
        ledger.setEmployeeId(employeeId);
        ledger.setLeaveTypeId(leaveTypeId);
        ledger.setYear(year);
        ledger.setTransactionDate(date);
        ledger.setTransactionType(type);
        ledger.setDays(days.setScale(2, RoundingMode.HALF_UP));
        ledger.setRemarks(remarks);
        ledgerRepo.save(ledger);
    }

    private record BalanceKey(Long employeeId, Long leaveTypeId, int year) {
    }
}
