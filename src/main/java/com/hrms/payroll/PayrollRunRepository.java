package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface PayrollRunRepository extends BaseRepository<PayrollRun> {
    List<PayrollRun> findByPeriodIdOrderByRunNumberDesc(Long periodId);
    Optional<PayrollRun> findFirstByPeriodIdOrderByRunNumberDesc(Long periodId);
    long countByPeriodId(Long periodId);
}
