package com.hrms.reimbursement;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ExpenseClaimRepository extends BaseRepository<ExpenseClaim> {
    Optional<ExpenseClaim> findByClaimNumber(String claimNumber);
    List<ExpenseClaim> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<ExpenseClaim> findByEmployeeIdInOrderByCreatedAtDesc(Collection<Long> employeeIds);
    List<ExpenseClaim> findByStatusInOrderByCreatedAtAsc(Collection<String> statuses);
    List<ExpenseClaim> findByStatusInAndEmployeeIdInOrderByCreatedAtAsc(Collection<String> statuses, Collection<Long> employeeIds);
    List<ExpenseClaim> findByClaimDateBetweenAndEmployeeIdIn(LocalDate from, LocalDate to, Collection<Long> employeeIds);
    List<ExpenseClaim> findByClaimDateBetween(LocalDate from, LocalDate to);
    long countByClaimNumberStartingWith(String prefix);
}
