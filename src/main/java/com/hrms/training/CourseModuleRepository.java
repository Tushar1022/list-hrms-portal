package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface CourseModuleRepository extends BaseRepository<CourseModule> {
    List<CourseModule> findByCourseIdOrderBySortOrderAscIdAsc(Long courseId);
}
