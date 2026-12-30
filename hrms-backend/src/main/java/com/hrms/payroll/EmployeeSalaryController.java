package com.hrms.payroll;

import com.hrms.audit.AuditService;
import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import com.hrms.security.UserDetailsServiceImpl;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payroll/employee-salaries")
public class EmployeeSalaryController extends CrudController<EmployeeSalary> {

    private final EmployeeSalaryService employeeSalaryService;
    private final AuditService auditService;

    public EmployeeSalaryController(EmployeeSalaryService employeeSalaryService, AuditService auditService) {
        super(employeeSalaryService);
        this.employeeSalaryService = employeeSalaryService;
        this.auditService = auditService;
    }

    @Override
    @GetMapping
    @RequirePermission(value = "PAYROLL.VIEW.ALL", sensitive = true, sensitiveEntity = "EMPLOYEE_SALARY")
    public ApiResponse<PageResponse<EmployeeSalary>> list(@RequestParam MultiValueMap<String, String> params) {
        ApiResponse<PageResponse<EmployeeSalary>> page = super.list(params);
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "EMPLOYEE_SALARY", null,
                "id,employeeId,grossSalary,bankAccountSnapshot", "Sensitive payroll salary listing");
        return page;
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission(value = "PAYROLL.VIEW.ALL", sensitive = true, sensitiveEntity = "EMPLOYEE_SALARY")
    public ApiResponse<EmployeeSalary> get(@PathVariable Long id) {
        EmployeeSalary salary = super.get(id).getData();
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "EMPLOYEE_SALARY", id,
                "grossSalary,bankAccountSnapshot,structureId", "Sensitive payroll salary detail");
        return ApiResponse.ok(salary);
    }

    @Override
    @PostMapping
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<EmployeeSalary> create(@Valid @RequestBody EmployeeSalary entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<EmployeeSalary> update(@PathVariable Long id, @RequestBody EmployeeSalary entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<EmployeeSalary> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }

    @GetMapping("/my")
    @RequirePermission(value = "PAYROLL.VIEW.OWN", sensitive = true, sensitiveEntity = "EMPLOYEE_SALARY")
    public ApiResponse<Map<String, Object>> my() {
        return ApiResponse.ok(employeeSalaryService.mySalary());
    }
}
