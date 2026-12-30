package com.hrms.lifecycle;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ProbationRecordRepository extends BaseRepository<ProbationRecord> {
    List<ProbationRecord> findByEmployeeIdOrderByStartDateDescIdDesc(Long employeeId);
}
