package com.hrms.reimbursement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ExpensePolicyRepository extends BaseRepository<ExpensePolicy> {
    List<ExpensePolicy> findByCategoryIdAndActiveTrue(Long categoryId);
}
