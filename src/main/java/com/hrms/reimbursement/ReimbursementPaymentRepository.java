package com.hrms.reimbursement;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ReimbursementPaymentRepository extends BaseRepository<ReimbursementPayment> {
    List<ReimbursementPayment> findByClaimId(Long claimId);
    List<ReimbursementPayment> findByPaymentDateBetweenAndEmployeeIdIn(LocalDate from, LocalDate to, Collection<Long> employeeIds);
    List<ReimbursementPayment> findByPaymentDateBetween(LocalDate from, LocalDate to);
}
