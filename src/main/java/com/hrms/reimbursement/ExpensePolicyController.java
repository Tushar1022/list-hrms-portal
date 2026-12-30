package com.hrms.reimbursement;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reimbursement/policies")
public class ExpensePolicyController extends CrudController<ExpensePolicy> {

    public ExpensePolicyController(ExpensePolicyService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"REIMBURSEMENT.POLICY.VIEW", "REIMBURSEMENT.VIEW.OWN"})
    public ApiResponse<PageResponse<ExpensePolicy>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"REIMBURSEMENT.POLICY.VIEW", "REIMBURSEMENT.VIEW.OWN"})
    public ApiResponse<ExpensePolicy> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpensePolicy> create(@Valid @RequestBody ExpensePolicy entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpensePolicy> update(@PathVariable Long id, @RequestBody ExpensePolicy entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpensePolicy> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
