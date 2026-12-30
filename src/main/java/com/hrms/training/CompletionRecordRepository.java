package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface CompletionRecordRepository extends BaseRepository<CompletionRecord> {
    Optional<CompletionRecord> findByCourseIdAndEmployeeId(Long courseId, Long employeeId);
    List<CompletionRecord> findByEmployeeIdOrderByCompletedAtDesc(Long employeeId);
    List<CompletionRecord> findByCourseIdOrderByCompletedAtDesc(Long courseId);
    long countByCourseId(Long courseId);
}
