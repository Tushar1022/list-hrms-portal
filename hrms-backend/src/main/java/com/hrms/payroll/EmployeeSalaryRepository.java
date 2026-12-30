package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeSalaryRepository extends BaseRepository<EmployeeSalary> {
    List<EmployeeSalary> findByEmployeeIdOrderByEffectiveFromDesc(Long employeeId);
    List<EmployeeSalary> findByEmployeeIdInAndStatus(Collection<Long> employeeIds, String status);
    List<EmployeeSalary> findByStatus(String status);
    Optional<EmployeeSalary> findFirstByEmployeeIdAndStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromDescIdDesc(
            Long employeeId, String status, LocalDate effectiveFrom);
}
