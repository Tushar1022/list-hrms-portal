package com.hrms.reimbursement;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class ExpensePolicyService extends CrudService<ExpensePolicy> {

    public ExpensePolicyService(ExpensePolicyRepository repository) {
        super(repository, ExpensePolicy.class, "ExpensePolicy");
    }

    @Override
    public ExpensePolicy create(ExpensePolicy entity) {
        validate(entity);
        return super.create(entity);
    }

    @Override
    public ExpensePolicy update(Long id, ExpensePolicy patch) {
        ExpensePolicy existing = get(id);
        ExpensePolicy merged = new ExpensePolicy();
        merged.setName(patch.getName() != null ? patch.getName() : existing.getName());
        merged.setMaxClaimAmount(patch.getMaxClaimAmount() != null ? patch.getMaxClaimAmount() : existing.getMaxClaimAmount());
        merged.setMaxPerLineAmount(patch.getMaxPerLineAmount() != null ? patch.getMaxPerLineAmount() : existing.getMaxPerLineAmount());
        validate(merged);
        return super.update(id, patch);
    }

    private void validate(ExpensePolicy entity) {
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
        if (entity.getMaxClaimAmount() != null && entity.getMaxClaimAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("maxClaimAmount must be greater than zero");
        }
        if (entity.getMaxPerLineAmount() != null && entity.getMaxPerLineAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("maxPerLineAmount must be greater than zero");
        }
    }
}
