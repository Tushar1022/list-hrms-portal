package com.hrms.lifecycle;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lifecycle/events")
@RequirePermission({"LIFECYCLE.MANAGE"})
public class LifecycleEventController extends CrudController<LifecycleEvent> {

    private final LifecycleEventService eventService;

    public LifecycleEventController(LifecycleEventService service) {
        super(service);
        this.eventService = service;
    }

    @Override
    @GetMapping
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<PageResponse<LifecycleEvent>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<LifecycleEvent> get(@PathVariable Long id) {
        return super.get(id);
    }

    @GetMapping("/employee/{employeeId}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<java.util.List<LifecycleEvent>> byEmployee(@PathVariable Long employeeId) {
        return ApiResponse.ok(eventService.getByEmployee(employeeId));
    }
}
