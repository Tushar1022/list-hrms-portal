package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface CourseAssignmentRepository extends BaseRepository<CourseAssignment> {
    List<CourseAssignment> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<CourseAssignment> findByCourseIdOrderByCreatedAtDesc(Long courseId);
    Optional<CourseAssignment> findByCourseIdAndEmployeeId(Long courseId, Long employeeId);
    long countByStatus(String status);
}
