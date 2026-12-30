package com.hrms.organization;

import com.hrms.common.BaseEntity;
import com.hrms.common.BaseRepository;
import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;

public abstract class CodeMasterService<E extends BaseEntity> extends CrudService<E> {

    protected CodeMasterService(BaseRepository<E> repository, Class<E> entityClass, String entityType) {
        super(repository, entityClass, entityType);
    }

    protected abstract String codeOf(E entity);

    @Override
    public E create(E entity) {
        checkCodeUnique(null, requireCode(entity));
        return super.create(entity);
    }

    @Override
    public E update(Long id, E patch) {
        get(id);
        String code = codeOf(patch);
        if (code != null) {
            checkCodeUnique(id, requireCode(patch));
        }
        return super.update(id, patch);
    }

    private String requireCode(E entity) {
        String code = codeOf(entity);
        if (code == null || code.isBlank()) {
            throw new BusinessException("Code is required for " + entityType);
        }
        return code.trim();
    }

    private void checkCodeUnique(Long id, String code) {
        boolean duplicate = repository.findAll().stream()
                .anyMatch(existing -> code.equalsIgnoreCase(codeOf(existing))
                        && (id == null || !id.equals(existing.getId())));
        if (duplicate) {
            throw new BusinessException("Code already exists: " + code);
        }
    }
}
