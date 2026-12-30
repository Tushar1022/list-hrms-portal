package com.hrms.request;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

@Service
public class RequestTypeService extends CrudService<RequestType> {

    private final RequestTypeRepository repository;

    public RequestTypeService(RequestTypeRepository repository) {
        super(repository, RequestType.class, "RequestType");
        this.repository = repository;
    }

    @Override
    public RequestType create(RequestType entity) {
        validate(entity);
        if (repository.existsByCodeIgnoreCase(entity.getCode())) {
            throw new BusinessException("Request type code already exists: " + entity.getCode());
        }
        entity.setCode(entity.getCode().trim().toUpperCase());
        return super.create(entity);
    }

    @Override
    public RequestType update(Long id, RequestType patch) {
        RequestType existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase();
            repository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) {
                    throw new BusinessException("Request type code already exists: " + code);
                }
            });
            patch.setCode(code);
        }
        if (patch.getSlaDays() < 0) {
            throw new BusinessException("slaDays cannot be negative");
        }
        if (patch.getName() != null && patch.getName().isBlank()) {
            throw new BusinessException("name cannot be blank");
        }
        if (patch.getName() == null) {
            patch.setName(existing.getName());
        }
        if (patch.getCode() == null) {
            patch.setCode(existing.getCode());
        }
        return super.update(id, patch);
    }

    private void validate(RequestType entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) {
            throw new BusinessException("code is required");
        }
        if (entity.getName() == null || entity.getName().isBlank()) {
            throw new BusinessException("name is required");
        }
        if (entity.getSlaDays() < 0) {
            throw new BusinessException("slaDays cannot be negative");
        }
    }
}
