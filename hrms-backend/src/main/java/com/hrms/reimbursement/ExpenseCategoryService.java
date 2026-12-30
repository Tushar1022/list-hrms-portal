package com.hrms.reimbursement;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class ExpenseCategoryService extends CrudService<ExpenseCategory> {

    private final ExpenseCategoryRepository repository;

    public ExpenseCategoryService(ExpenseCategoryRepository repository) {
        super(repository, ExpenseCategory.class, "ExpenseCategory");
        this.repository = repository;
    }

    @Override
    public ExpenseCategory create(ExpenseCategory entity) {
        validate(entity);
        if (repository.existsByCodeIgnoreCase(entity.getCode())) {
            throw new BusinessException("Expense category code already exists: " + entity.getCode());
        }
        entity.setCode(entity.getCode().trim().toUpperCase());
        return super.create(entity);
    }

    @Override
    public ExpenseCategory update(Long id, ExpenseCategory patch) {
        ExpenseCategory existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase();
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) {
                    throw new BusinessException("Expense category code already exists: " + code);
                }
            });
            patch.setCode(code);
        }
        if (patch.getName() != null && patch.getName().isBlank()) throw new BusinessException("name cannot be blank");
        if (patch.getMaxAmount() != null && patch.getMaxAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("maxAmount must be greater than zero");
        }
        if (patch.getName() == null) patch.setName(existing.getName());
        if (patch.getCode() == null) patch.setCode(existing.getCode());
        return super.update(id, patch);
    }

    private void validate(ExpenseCategory entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
        if (entity.getMaxAmount() != null && entity.getMaxAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("maxAmount must be greater than zero");
        }
    }
}
