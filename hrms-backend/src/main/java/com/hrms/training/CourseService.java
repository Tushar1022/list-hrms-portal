package com.hrms.training;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class CourseService extends CrudService<Course> {
    private final CourseRepository repository;

    public CourseService(CourseRepository repository) {
        super(repository, Course.class, "Course");
        this.repository = repository;
    }

    @Override
    public Course create(Course entity) {
        validate(entity);
        String code = entity.getCode().trim().toUpperCase(Locale.ROOT);
        if (repository.existsByCodeIgnoreCase(code)) throw new BusinessException("Course code already exists: " + code);
        entity.setCode(code);
        if (entity.getStatus() == null || entity.getStatus().isBlank()) entity.setStatus("DRAFT");
        return super.create(entity);
    }

    @Override
    public Course update(Long id, Course patch) {
        Course existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase(Locale.ROOT);
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) throw new BusinessException("Course code already exists: " + code);
            });
            patch.setCode(code);
        } else {
            patch.setCode(existing.getCode());
        }
        if (patch.getTitle() == null || patch.getTitle().isBlank()) patch.setTitle(existing.getTitle());
        if (patch.getStatus() == null || patch.getStatus().isBlank()) patch.setStatus(existing.getStatus());
        return super.update(id, patch);
    }

    private void validate(Course entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getTitle() == null || entity.getTitle().isBlank()) throw new BusinessException("title is required");
    }
}
