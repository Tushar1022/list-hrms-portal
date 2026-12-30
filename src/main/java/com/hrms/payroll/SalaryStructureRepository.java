package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface SalaryStructureRepository extends BaseRepository<SalaryStructure> {
    Optional<SalaryStructure> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
