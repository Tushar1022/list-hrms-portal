package com.hrms.leave;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface LeaveLedgerRepository extends BaseRepository<LeaveLedger> {

    List<LeaveLedger> findByEmployeeIdAndLeaveTypeIdAndYearOrderByTransactionDateDescIdDesc(
            Long employeeId, Long leaveTypeId, int year);

    List<LeaveLedger> findByEmployeeIdAndYearOrderByTransactionDateDescIdDesc(Long employeeId, int year);

    List<LeaveLedger> findByReferenceIdAndTransactionType(Long referenceId, String transactionType);
}
