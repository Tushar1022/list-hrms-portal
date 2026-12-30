package com.hrms.organization;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/organization/employment-statuses")
@RequirePermission({"ORG.MASTER.MANAGE"})
public class EmploymentStatusController extends CrudController<EmploymentStatus> {

    public EmploymentStatusController(EmploymentStatusService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<PageResponse<EmploymentStatus>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<EmploymentStatus> get(@PathVariable Long id) {
        return super.get(id);
    }
}
