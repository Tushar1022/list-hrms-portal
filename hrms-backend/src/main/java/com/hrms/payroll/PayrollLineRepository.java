package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface PayrollLineRepository extends BaseRepository<PayrollLine> {
    List<PayrollLine> findByRunIdOrderByEmployeeIdAsc(Long runId);
    Optional<PayrollLine> findByRunIdAndEmployeeId(Long runId, Long employeeId);
    void deleteByRunId(Long runId);
}
