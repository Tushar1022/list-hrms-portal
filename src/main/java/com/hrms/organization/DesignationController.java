package com.hrms.organization;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/organization/designations")
@RequirePermission({"ORG.MASTER.MANAGE"})
public class DesignationController extends CrudController<Designation> {

    public DesignationController(DesignationService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<PageResponse<Designation>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<Designation> get(@PathVariable Long id) {
        return super.get(id);
    }
}
