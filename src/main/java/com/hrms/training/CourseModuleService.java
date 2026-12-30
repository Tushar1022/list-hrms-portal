package com.hrms.training;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

@Service
public class CourseModuleService extends CrudService<CourseModule> {
    private final CourseRepository courseRepository;

    public CourseModuleService(CourseModuleRepository repository, CourseRepository courseRepository) {
        super(repository, CourseModule.class, "CourseModule");
        this.courseRepository = courseRepository;
    }

    @Override
    public CourseModule create(CourseModule entity) {
        if (entity.getCourseId() == null) throw new BusinessException("courseId is required");
        courseRepository.findById(entity.getCourseId()).orElseThrow(() -> new BusinessException("Course not found"));
        if (entity.getTitle() == null || entity.getTitle().isBlank()) throw new BusinessException("title is required");
        return super.create(entity);
    }
}
