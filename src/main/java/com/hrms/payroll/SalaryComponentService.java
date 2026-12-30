package com.hrms.payroll;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Set;

@Service
public class SalaryComponentService extends CrudService<SalaryComponent> {

    private final SalaryComponentRepository repository;

    public SalaryComponentService(SalaryComponentRepository repository) {
        super(repository, SalaryComponent.class, "SalaryComponent");
        this.repository = repository;
    }

    @Override
    public SalaryComponent create(SalaryComponent entity) {
        validate(entity);
        if (repository.existsByCodeIgnoreCase(entity.getCode())) {
            throw new BusinessException("Salary component code already exists: " + entity.getCode());
        }
        entity.setCode(entity.getCode().trim().toUpperCase(Locale.ROOT));
        entity.setType(entity.getType().trim().toUpperCase(Locale.ROOT));
        entity.setCalculationType(entity.getCalculationType().trim().toUpperCase(Locale.ROOT));
        return super.create(entity);
    }

    @Override
    public SalaryComponent update(Long id, SalaryComponent patch) {
        SalaryComponent existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase(Locale.ROOT);
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) throw new BusinessException("Salary component code already exists: " + code);
            });
            patch.setCode(code);
        }
        SalaryComponent merged = new SalaryComponent();
        merged.setCode(patch.getCode() != null ? patch.getCode() : existing.getCode());
        merged.setName(patch.getName() != null ? patch.getName() : existing.getName());
        merged.setType(patch.getType() != null ? patch.getType() : existing.getType());
        merged.setCalculationType(patch.getCalculationType() != null ? patch.getCalculationType() : existing.getCalculationType());
        validate(merged);
        if (patch.getType() != null) patch.setType(patch.getType().trim().toUpperCase(Locale.ROOT));
        if (patch.getCalculationType() != null) patch.setCalculationType(patch.getCalculationType().trim().toUpperCase(Locale.ROOT));
        return super.update(id, patch);
    }

    private void validate(SalaryComponent entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
        if (entity.getType() == null || !Set.of("EARNING", "DEDUCTION").contains(entity.getType().toUpperCase(Locale.ROOT))) {
            throw new BusinessException("type must be EARNING or DEDUCTION");
        }
        if (entity.getCalculationType() == null
                || !Set.of("FLAT", "PERCENTAGE").contains(entity.getCalculationType().toUpperCase(Locale.ROOT))) {
            throw new BusinessException("calculationType must be FLAT or PERCENTAGE");
        }
    }
}
