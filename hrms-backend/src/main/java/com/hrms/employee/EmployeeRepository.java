package com.hrms.employee;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends BaseRepository<Employee> {
    Optional<Employee> findByEmployeeCode(String employeeCode);
    Optional<Employee> findByWorkEmailIgnoreCase(String workEmail);
    List<Employee> findByReportingManagerId(Long managerId);
    List<Employee> findByDepartmentId(Long departmentId);
    List<Employee> findByLocationId(Long locationId);
    long countByEmploymentStatus(String status);
    boolean existsByEmployeeCode(String employeeCode);
}
