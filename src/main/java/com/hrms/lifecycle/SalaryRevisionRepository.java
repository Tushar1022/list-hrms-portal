package com.hrms.lifecycle;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface SalaryRevisionRepository extends BaseRepository<SalaryRevision> {
    List<SalaryRevision> findByEmployeeIdOrderByEffectiveDateDescIdDesc(Long employeeId);
}
