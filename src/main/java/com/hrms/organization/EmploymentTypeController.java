package com.hrms.organization;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/organization/employment-types")
@RequirePermission({"ORG.MASTER.MANAGE"})
public class EmploymentTypeController extends CrudController<EmploymentType> {

    public EmploymentTypeController(EmploymentTypeService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<PageResponse<EmploymentType>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<EmploymentType> get(@PathVariable Long id) {
        return super.get(id);
    }
}
