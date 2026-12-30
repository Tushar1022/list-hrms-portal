package com.hrms.leave;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave/policies")
public class LeavePolicyController extends CrudController<LeavePolicy> {

    public LeavePolicyController(LeavePolicyService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("LEAVE.POLICY.VIEW")
    public ApiResponse<PageResponse<LeavePolicy>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("LEAVE.POLICY.VIEW")
    public ApiResponse<LeavePolicy> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("LEAVE.POLICY.MANAGE")
    public ApiResponse<LeavePolicy> create(@Valid @RequestBody LeavePolicy entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("LEAVE.POLICY.MANAGE")
    public ApiResponse<LeavePolicy> update(@PathVariable Long id, @RequestBody LeavePolicy entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("LEAVE.POLICY.MANAGE")
    public ApiResponse<LeavePolicy> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
