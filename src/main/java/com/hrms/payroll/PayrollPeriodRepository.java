package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface PayrollPeriodRepository extends BaseRepository<PayrollPeriod> {
    Optional<PayrollPeriod> findByYearAndMonth(int year, int month);
}
