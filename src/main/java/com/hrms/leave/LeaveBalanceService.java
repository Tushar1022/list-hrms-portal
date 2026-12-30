package com.hrms.leave;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class LeaveBalanceService extends CrudService<LeaveBalance> {

    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveLedgerRepository leaveLedgerRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;

    public LeaveBalanceService(LeaveBalanceRepository leaveBalanceRepository,
                               LeaveLedgerRepository leaveLedgerRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               EmployeeRepository employeeRepository) {
        super(leaveBalanceRepository, LeaveBalance.class, "LeaveBalance");
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveLedgerRepository = leaveLedgerRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
    }

    @Transactional
    public LeaveBalance getOrCreateBalance(Long employeeId, Long leaveTypeId, int year) {
        if (employeeId == null || leaveTypeId == null) {
            throw new BusinessException("employeeId and leaveTypeId are required");
        }
        return leaveBalanceRepository.findByEmployeeIdAndLeaveTypeIdAndYear(employeeId, leaveTypeId, year)
                .orElseGet(() -> {
                    LeaveBalance balance = new LeaveBalance();
                    balance.setEmployeeId(employeeId);
                    balance.setLeaveTypeId(leaveTypeId);
                    balance.setYear(year);
                    balance.setEntitlement(BigDecimal.ZERO);
                    balance.setAccrued(BigDecimal.ZERO);
                    balance.setUsed(BigDecimal.ZERO);
                    balance.setPending(BigDecimal.ZERO);
                    balance.setCarriedForward(BigDecimal.ZERO);
                    balance.setAdjusted(BigDecimal.ZERO);
                    LeaveBalance saved = leaveBalanceRepository.save(balance);
                    auditService.logCurrent("CREATE", entityType, saved.getId(),
                            "Initialized leave balance for employee #" + employeeId
                                    + ", leave type #" + leaveTypeId + ", year " + year);
                    return saved;
                });
    }

    @Transactional
    public LeaveBalance adjustBalance(Long employeeId, Long leaveTypeId, int year,
                                      BigDecimal delta, String remarks) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException("Adjustment days must be a non-zero value");
        }
        LeaveBalance balance = getOrCreateBalance(employeeId, leaveTypeId, year);
        balance.setAdjusted(normalize(balance.getAdjusted().add(delta)));
        LeaveBalance saved = leaveBalanceRepository.save(balance);
        recordLedger(employeeId, leaveTypeId, year, LocalDate.now(), "ADJUSTMENT", delta, null, remarks);
        auditService.logStatus("ADJUST", entityType, saved.getId(),
                "Adjusted leave balance by " + delta + " for employee #" + employeeId
                        + ", leave type #" + leaveTypeId + ", year " + year
                        + (remarks == null || remarks.isBlank() ? "" : ": " + remarks));
        return saved;
    }

    @Transactional
    public int accrueMonthly(int year, int month) {
        if (month < 1 || month > 12) {
            throw new BusinessException("Month must be between 1 and 12");
        }
        LocalDate transactionDate = YearMonth.of(year, month).atDay(1);
        List<LeaveType> leaveTypes = leaveTypeRepository.findAll().stream()
                .filter(LeaveType::isActive)
                .filter(type -> type.getAccrualRatePerMonth() != null
                        && type.getAccrualRatePerMonth().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        List<Employee> employees = employeeRepository.findAll().stream()
                .filter(Employee::isActive)
                .toList();
        int updated = 0;
        for (Employee employee : employees) {
            for (LeaveType leaveType : leaveTypes) {
                LeaveBalance balance = getOrCreateBalance(employee.getId(), leaveType.getId(), year);
                balance.setAccrued(normalize(balance.getAccrued().add(leaveType.getAccrualRatePerMonth())));
                leaveBalanceRepository.save(balance);
                recordLedger(employee.getId(), leaveType.getId(), year, transactionDate, "ACCRUAL",
                        leaveType.getAccrualRatePerMonth(), null,
                        "Monthly accrual for " + YearMonth.of(year, month));
                updated++;
            }
        }
        auditService.logCurrent("ACCRUE_MONTHLY", entityType, null,
                "Accrued monthly leave for " + updated + " balance(s), " + YearMonth.of(year, month));
        return updated;
    }

    @Transactional
    public int carryForwardYear(int fromYear, int toYear) {
        if (toYear <= fromYear) {
            throw new BusinessException("toYear must be after fromYear");
        }
        LocalDate transactionDate = LocalDate.of(toYear, 1, 1);
        int carried = 0;
        for (LeaveBalance balance : leaveBalanceRepository.findByYear(fromYear)) {
            LeaveType leaveType = leaveTypeRepository.findById(balance.getLeaveTypeId()).orElse(null);
            if (leaveType == null || leaveType.getCarryForwardMaxDays() <= 0) continue;
            BigDecimal available = available(balance);
            BigDecimal amount = available.min(BigDecimal.valueOf(leaveType.getCarryForwardMaxDays()));
            if (amount.compareTo(BigDecimal.ZERO) <= 0) continue;
            LeaveBalance target = getOrCreateBalance(balance.getEmployeeId(), balance.getLeaveTypeId(), toYear);
            target.setCarriedForward(normalize(target.getCarriedForward().add(amount)));
            leaveBalanceRepository.save(target);
            recordLedger(balance.getEmployeeId(), balance.getLeaveTypeId(), toYear, transactionDate,
                    "CARRY_FORWARD", amount, balance.getId(),
                    "Carry forward from " + fromYear + " to " + toYear);
            carried++;
        }
        auditService.logCurrent("CARRY_FORWARD", entityType, null,
                "Carried forward " + carried + " balance(s) from " + fromYear + " to " + toYear);
        return carried;
    }

    public BigDecimal available(LeaveBalance balance) {
        BigDecimal sum = balance.getEntitlement()
                .add(balance.getAccrued())
                .add(balance.getCarriedForward())
                .add(balance.getAdjusted())
                .subtract(balance.getUsed())
                .subtract(balance.getPending());
        return normalize(sum);
    }

    public void recordLedger(Long employeeId, Long leaveTypeId, int year, LocalDate transactionDate,
                             String transactionType, BigDecimal days, Long referenceId, String remarks) {
        LeaveLedger ledger = new LeaveLedger();
        ledger.setEmployeeId(employeeId);
        ledger.setLeaveTypeId(leaveTypeId);
        ledger.setYear(year);
        ledger.setTransactionDate(transactionDate != null ? transactionDate : LocalDate.now());
        ledger.setTransactionType(transactionType);
        ledger.setDays(normalize(days));
        ledger.setReferenceId(referenceId);
        ledger.setRemarks(remarks);
        leaveLedgerRepository.save(ledger);
    }

    public static BigDecimal normalize(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
