package com.hrms.employee;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees/{employeeId}/change-history")
public class EmployeeChangeHistoryController {

    private final EmployeeChangeHistoryService historyService;

    public EmployeeChangeHistoryController(EmployeeChangeHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<List<EmployeeChangeHistory>> get(@PathVariable Long employeeId) {
        return ApiResponse.ok(historyService.get(employeeId));
    }
}
