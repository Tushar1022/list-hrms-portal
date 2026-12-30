package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface PayrollInputRepository extends BaseRepository<PayrollInput> {
    List<PayrollInput> findByPeriodIdOrderByIdAsc(Long periodId);
    List<PayrollInput> findByPeriodIdAndEmployeeId(Long periodId, Long employeeId);
}
