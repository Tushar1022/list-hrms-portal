package com.hrms.attendance;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attendance/policies")
public class AttendancePolicyController extends CrudController<AttendancePolicy> {

    public AttendancePolicyController(AttendancePolicyService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("ATTENDANCE.POLICY.VIEW")
    public ApiResponse<PageResponse<AttendancePolicy>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("ATTENDANCE.POLICY.VIEW")
    public ApiResponse<AttendancePolicy> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("ATTENDANCE.POLICY.MANAGE")
    public ApiResponse<AttendancePolicy> create(@Valid @RequestBody AttendancePolicy entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("ATTENDANCE.POLICY.MANAGE")
    public ApiResponse<AttendancePolicy> update(@PathVariable Long id, @RequestBody AttendancePolicy entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("ATTENDANCE.POLICY.MANAGE")
    public ApiResponse<AttendancePolicy> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
