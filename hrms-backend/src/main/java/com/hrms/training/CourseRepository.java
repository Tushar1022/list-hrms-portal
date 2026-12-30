package com.hrms.training;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface CourseRepository extends BaseRepository<Course> {
    Optional<Course> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
