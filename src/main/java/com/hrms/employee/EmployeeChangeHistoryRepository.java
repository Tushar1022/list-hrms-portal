package com.hrms.employee;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeChangeHistoryRepository extends BaseRepository<EmployeeChangeHistory> {
    List<EmployeeChangeHistory> findByEmployeeId(Long employeeId);
    Optional<EmployeeChangeHistory> findFirstByEmployeeIdOrderByIdDesc(Long employeeId);
}
