package com.hrms.employee;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface EmploymentRecordRepository extends BaseRepository<EmploymentRecord> {
    List<EmploymentRecord> findByEmployeeId(Long employeeId);
    Optional<EmploymentRecord> findFirstByEmployeeIdOrderByIdDesc(Long employeeId);
}
