package com.hrms.payroll;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payroll/components")
public class SalaryComponentController extends CrudController<SalaryComponent> {

    public SalaryComponentController(SalaryComponentService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"PAYROLL.VIEW.ALL", "PAYROLL.CONFIGURE"})
    public ApiResponse<PageResponse<SalaryComponent>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"PAYROLL.VIEW.ALL", "PAYROLL.CONFIGURE"})
    public ApiResponse<SalaryComponent> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryComponent> create(@Valid @RequestBody SalaryComponent entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryComponent> update(@PathVariable Long id, @RequestBody SalaryComponent entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryComponent> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
