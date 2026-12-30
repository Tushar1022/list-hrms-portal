package com.hrms.reimbursement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ExpenseLineRepository extends BaseRepository<ExpenseLine> {
    List<ExpenseLine> findByClaimIdOrderByIdAsc(Long claimId);
    void deleteByClaimId(Long claimId);
}
