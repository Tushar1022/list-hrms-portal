package com.hrms.reward;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class RecognitionCategoryService extends CrudService<RecognitionCategory> {
    private final RecognitionCategoryRepository repository;

    public RecognitionCategoryService(RecognitionCategoryRepository repository) {
        super(repository, RecognitionCategory.class, "RecognitionCategory");
        this.repository = repository;
    }

    @Override
    public RecognitionCategory create(RecognitionCategory entity) {
        validate(entity);
        String code = entity.getCode().trim().toUpperCase(Locale.ROOT);
        if (repository.existsByCodeIgnoreCase(code)) throw new BusinessException("Category code already exists");
        entity.setCode(code);
        return super.create(entity);
    }

    @Override
    public RecognitionCategory update(Long id, RecognitionCategory patch) {
        RecognitionCategory existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase(Locale.ROOT);
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) throw new BusinessException("Category code already exists");
            });
            patch.setCode(code);
        } else {
            patch.setCode(existing.getCode());
        }
        if (patch.getName() == null || patch.getName().isBlank()) patch.setName(existing.getName());
        return super.update(id, patch);
    }

    private void validate(RecognitionCategory entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
    }
}
