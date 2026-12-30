package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PayslipRepository extends BaseRepository<Payslip> {
    List<Payslip> findByRunIdOrderByEmployeeIdAsc(Long runId);
    List<Payslip> findByEmployeeIdOrderByPeriodYearDescPeriodMonthDesc(Long employeeId);
    List<Payslip> findByEmployeeIdInOrderByPeriodYearDescPeriodMonthDesc(Collection<Long> employeeIds);
    Optional<Payslip> findByPayrollLineId(Long payrollLineId);
}
