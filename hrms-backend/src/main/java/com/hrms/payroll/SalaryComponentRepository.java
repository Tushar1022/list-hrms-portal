package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface SalaryComponentRepository extends BaseRepository<SalaryComponent> {
    Optional<SalaryComponent> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
    List<SalaryComponent> findByActiveTrueOrderByIdAsc();
}
