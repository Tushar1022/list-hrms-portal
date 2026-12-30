package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface AssessmentAttemptRepository extends BaseRepository<AssessmentAttempt> {
    List<AssessmentAttempt> findByAssessmentIdAndEmployeeIdOrderByAttemptedAtDesc(Long assessmentId, Long employeeId);
}
