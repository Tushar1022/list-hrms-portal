package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface AssessmentRepository extends BaseRepository<Assessment> {
    List<Assessment> findByCourseIdOrderByIdAsc(Long courseId);
}
