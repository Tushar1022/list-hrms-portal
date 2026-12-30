package com.hrms.document;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class LetterTemplateService extends CrudService<LetterTemplate> {

    private final LetterTemplateRepository repository;

    public LetterTemplateService(LetterTemplateRepository repository) {
        super(repository, LetterTemplate.class, "LetterTemplate");
        this.repository = repository;
    }

    @Override
    public LetterTemplate create(LetterTemplate entity) {
        validate(entity);
        String code = entity.getCode().trim().toUpperCase(Locale.ROOT);
        if (repository.existsByCodeIgnoreCase(code)) throw new BusinessException("Template code already exists: " + code);
        entity.setCode(code);
        entity.setCategory(entity.getCategory().trim().toUpperCase(Locale.ROOT));
        return super.create(entity);
    }

    @Override
    public LetterTemplate update(Long id, LetterTemplate patch) {
        LetterTemplate existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase(Locale.ROOT);
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) throw new BusinessException("Template code already exists: " + code);
            });
            patch.setCode(code);
        } else {
            patch.setCode(existing.getCode());
        }
        if (patch.getName() == null || patch.getName().isBlank()) patch.setName(existing.getName());
        if (patch.getCategory() == null || patch.getCategory().isBlank()) patch.setCategory(existing.getCategory());
        else patch.setCategory(patch.getCategory().trim().toUpperCase(Locale.ROOT));
        if (patch.getBodyTemplate() == null || patch.getBodyTemplate().isBlank()) patch.setBodyTemplate(existing.getBodyTemplate());
        return super.update(id, patch);
    }

    private void validate(LetterTemplate entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
        if (entity.getCategory() == null || entity.getCategory().isBlank()) throw new BusinessException("category is required");
        if (entity.getBodyTemplate() == null || entity.getBodyTemplate().isBlank()) throw new BusinessException("bodyTemplate is required");
    }
}
