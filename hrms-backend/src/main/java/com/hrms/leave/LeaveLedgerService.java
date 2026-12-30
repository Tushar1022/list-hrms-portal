package com.hrms.leave;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class LeaveLedgerService extends CrudService<LeaveLedger> {

    private final LeaveLedgerRepository leaveLedgerRepository;

    public LeaveLedgerService(LeaveLedgerRepository leaveLedgerRepository) {
        super(leaveLedgerRepository, LeaveLedger.class, "LeaveLedger");
        this.leaveLedgerRepository = leaveLedgerRepository;
    }

    @Override
    public LeaveLedger create(LeaveLedger entity) {
        validate(entity);
        return super.create(entity);
    }

    private static void validate(LeaveLedger entry) {
        if (entry.getEmployeeId() == null || entry.getLeaveTypeId() == null) {
            throw new BusinessException("employeeId and leaveTypeId are required");
        }
        if (entry.getTransactionDate() == null) entry.setTransactionDate(LocalDate.now());
        if (entry.getTransactionType() == null || entry.getTransactionType().isBlank()) {
            throw new BusinessException("transactionType is required");
        }
        if (entry.getDays() == null) {
            throw new BusinessException("days is required");
        }
    }
}
