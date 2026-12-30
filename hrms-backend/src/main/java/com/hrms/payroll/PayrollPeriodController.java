package com.hrms.payroll;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payroll/periods")
public class PayrollPeriodController extends CrudController<PayrollPeriod> {

    private final PayrollPeriodService periodService;

    public PayrollPeriodController(PayrollPeriodService periodService) {
        super(periodService);
        this.periodService = periodService;
    }

    @Override
    @GetMapping
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<PageResponse<PayrollPeriod>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<PayrollPeriod> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<PayrollPeriod> create(@Valid @RequestBody PayrollPeriod entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<PayrollPeriod> update(@PathVariable Long id, @RequestBody PayrollPeriod entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<PayrollPeriod> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }

    @PostMapping("/{id}/status")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<PayrollPeriod> changeStatus(@PathVariable Long id,
                                                   @Valid @RequestBody PayrollPeriodService.StatusRequest request) {
        return ApiResponse.ok("Period status updated", periodService.changeStatus(id, request.getStatus()));
    }
}
