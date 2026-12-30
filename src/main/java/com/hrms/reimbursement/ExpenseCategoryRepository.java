package com.hrms.reimbursement;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface ExpenseCategoryRepository extends BaseRepository<ExpenseCategory> {
    Optional<ExpenseCategory> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
