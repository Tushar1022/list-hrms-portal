package com.hrms.employee;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeContactRepository extends BaseRepository<EmployeeContact> {
    List<EmployeeContact> findByEmployeeId(Long employeeId);
    Optional<EmployeeContact> findFirstByEmployeeIdOrderByIdDesc(Long employeeId);
}
