package com.hrms.training;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/training/courses")
public class CourseController extends CrudController<Course> {

    private final TrainingService trainingService;

    public CourseController(CourseService courseService, TrainingService trainingService) {
        super(courseService);
        this.trainingService = trainingService;
    }

    @Override
    @GetMapping
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<PageResponse<Course>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<Course> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Course> create(@Valid @RequestBody Course entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Course> update(@PathVariable Long id, @RequestBody Course entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Course> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }

    @PostMapping("/{id}/publish")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Course> publish(@PathVariable Long id) {
        return ApiResponse.ok("Course published", trainingService.publish(id));
    }
}
