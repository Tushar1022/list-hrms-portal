package com.hrms.reimbursement;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reimbursement/categories")
public class ExpenseCategoryController extends CrudController<ExpenseCategory> {

    public ExpenseCategoryController(ExpenseCategoryService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission({"REIMBURSEMENT.POLICY.VIEW", "REIMBURSEMENT.VIEW.OWN"})
    public ApiResponse<PageResponse<ExpenseCategory>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission({"REIMBURSEMENT.POLICY.VIEW", "REIMBURSEMENT.VIEW.OWN"})
    public ApiResponse<ExpenseCategory> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpenseCategory> create(@Valid @RequestBody ExpenseCategory entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpenseCategory> update(@PathVariable Long id, @RequestBody ExpenseCategory entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("REIMBURSEMENT.POLICY.MANAGE")
    public ApiResponse<ExpenseCategory> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
