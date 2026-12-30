package com.hrms.lifecycle;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lifecycle/onboarding")
@RequirePermission({"LIFECYCLE.MANAGE"})
public class OnboardingTaskController extends CrudController<OnboardingTask> {

    private final OnboardingTaskService taskService;

    public OnboardingTaskController(OnboardingTaskService service) {
        super(service);
        this.taskService = service;
    }

    @Override
    @GetMapping
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<PageResponse<OnboardingTask>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<OnboardingTask> get(@PathVariable Long id) {
        return super.get(id);
    }

    @GetMapping("/employee/{employeeId}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<java.util.List<OnboardingTask>> byEmployee(@PathVariable Long employeeId) {
        return ApiResponse.ok(taskService.getByEmployee(employeeId));
    }
}
