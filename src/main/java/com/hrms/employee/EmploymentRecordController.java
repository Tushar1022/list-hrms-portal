package com.hrms.employee;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees/{employeeId}/employment-records")
public class EmploymentRecordController {

    private final EmploymentRecordService recordService;

    public EmploymentRecordController(EmploymentRecordService recordService) {
        this.recordService = recordService;
    }

    @GetMapping
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<List<EmploymentRecord>> get(@PathVariable Long employeeId) {
        return ApiResponse.ok(recordService.get(employeeId));
    }

    @PostMapping
    @RequirePermission("EMPLOYEE.UPDATE")
    public ApiResponse<EmploymentRecord> create(@PathVariable Long employeeId,
                                                @RequestBody EmploymentRecord record) {
        return ApiResponse.ok("Created successfully", recordService.create(employeeId, record));
    }
}
