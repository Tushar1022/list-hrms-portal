package com.hrms.lifecycle;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lifecycle/probation")
@RequirePermission({"LIFECYCLE.MANAGE"})
public class ProbationRecordController extends CrudController<ProbationRecord> {

    private final ProbationRecordService probationService;

    public ProbationRecordController(ProbationRecordService service) {
        super(service);
        this.probationService = service;
    }

    @Override
    @GetMapping
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<PageResponse<ProbationRecord>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<ProbationRecord> get(@PathVariable Long id) {
        return super.get(id);
    }

    @GetMapping("/employee/{employeeId}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<java.util.List<ProbationRecord>> byEmployee(@PathVariable Long employeeId) {
        return ApiResponse.ok(probationService.getByEmployee(employeeId));
    }
}
