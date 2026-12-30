package com.hrms.training;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/training/modules")
public class CourseModuleController extends CrudController<CourseModule> {

    private final TrainingService trainingService;

    public CourseModuleController(CourseModuleService service, TrainingService trainingService) {
        super(service);
        this.trainingService = trainingService;
    }

    @GetMapping("/course/{courseId}")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<List<CourseModule>> byCourse(@PathVariable Long courseId) {
        return ApiResponse.ok(trainingService.modules(courseId));
    }

    @Override
    @GetMapping
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<PageResponse<CourseModule>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<CourseModule> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<CourseModule> create(@Valid @RequestBody CourseModule entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<CourseModule> update(@PathVariable Long id, @RequestBody CourseModule entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<CourseModule> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
