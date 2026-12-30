package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends BaseRepository<Enrollment> {
    Optional<Enrollment> findByCourseIdAndEmployeeId(Long courseId, Long employeeId);
    List<Enrollment> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<Enrollment> findByCourseIdOrderByCreatedAtDesc(Long courseId);
}
