package com.hrms.payroll;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.common.ResourceNotFoundException;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SalaryStructureService extends CrudService<SalaryStructure> {

    private final SalaryStructureRepository structureRepository;
    private final SalaryStructureComponentRepository structureComponentRepository;
    private final SalaryComponentRepository componentRepository;
    private final AuditService audit;

    public SalaryStructureService(SalaryStructureRepository repository,
                                  SalaryStructureComponentRepository structureComponentRepository,
                                  SalaryComponentRepository componentRepository,
                                  AuditService audit) {
        super(repository, SalaryStructure.class, "SalaryStructure");
        this.structureRepository = repository;
        this.structureComponentRepository = structureComponentRepository;
        this.componentRepository = componentRepository;
        this.audit = audit;
    }

    @Override
    public SalaryStructure create(SalaryStructure entity) {
        validate(entity);
        if (structureRepository.existsByCodeIgnoreCase(entity.getCode())) {
            throw new BusinessException("Salary structure code already exists: " + entity.getCode());
        }
        entity.setCode(entity.getCode().trim().toUpperCase(Locale.ROOT));
        return super.create(entity);
    }

    @Override
    public SalaryStructure update(Long id, SalaryStructure patch) {
        SalaryStructure existing = get(id);
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            String code = patch.getCode().trim().toUpperCase(Locale.ROOT);
            structureRepository.findByCodeIgnoreCase(code).ifPresent(found -> {
                if (!found.getId().equals(id)) throw new BusinessException("Salary structure code already exists: " + code);
            });
            patch.setCode(code);
        }
        SalaryStructure merged = new SalaryStructure();
        merged.setCode(patch.getCode() != null ? patch.getCode() : existing.getCode());
        merged.setName(patch.getName() != null ? patch.getName() : existing.getName());
        validate(merged);
        return super.update(id, patch);
    }

    @Transactional(readOnly = true)
    public List<SalaryStructureComponent> components(Long structureId) {
        get(structureId);
        return structureComponentRepository.findByStructureIdOrderBySortOrderAscIdAsc(structureId);
    }

    @Transactional
    public SalaryStructureComponent addComponent(Long structureId, ComponentRequest request) {
        SalaryStructure structure = get(structureId);
        SalaryComponent component = componentRepository.findById(request.getComponentId())
                .orElseThrow(() -> new ResourceNotFoundException("SalaryComponent", request.getComponentId()));
        if (!component.isActive()) throw new BusinessException("Salary component is inactive");
        SalaryStructureComponent mapping = structureComponentRepository
                .findByStructureIdAndComponentId(structureId, component.getId()).orElseGet(SalaryStructureComponent::new);
        mapping.setStructureId(structureId);
        mapping.setComponentId(component.getId());
        mapping.setAmount(request.getAmount() == null ? BigDecimal.ZERO : request.getAmount().setScale(2, java.math.RoundingMode.HALF_UP));
        mapping.setPercentage(request.getPercentage() == null ? BigDecimal.ZERO : request.getPercentage().setScale(2, java.math.RoundingMode.HALF_UP));
        mapping.setSortOrder(request.getSortOrder());
        SalaryStructureComponent saved = structureComponentRepository.save(mapping);
        audit.logCurrent("ADD_COMPONENT", "SALARY_STRUCTURE", structureId,
                "Configured component " + component.getCode() + " on structure " + structure.getCode());
        return saved;
    }

    @Transactional
    public SalaryStructureComponent removeComponent(Long structureId, Long componentId) {
        get(structureId);
        SalaryStructureComponent mapping = structureComponentRepository
                .findByStructureIdAndComponentId(structureId, componentId)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructureComponent", componentId));
        structureComponentRepository.delete(mapping);
        audit.logCurrent("REMOVE_COMPONENT", "SALARY_STRUCTURE", structureId,
                "Removed component #" + componentId + " from structure #" + structureId);
        return mapping;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<SalaryStructureComponent>> componentsForStructures(List<Long> structureIds) {
        if (structureIds == null || structureIds.isEmpty()) return Map.of();
        return structureComponentRepository.findAllById(structureIds).stream()
                .collect(Collectors.groupingBy(SalaryStructureComponent::getStructureId));
    }

    private void validate(SalaryStructure entity) {
        if (entity.getCode() == null || entity.getCode().isBlank()) throw new BusinessException("code is required");
        if (entity.getName() == null || entity.getName().isBlank()) throw new BusinessException("name is required");
    }

    @Getter
    @Setter
    public static class ComponentRequest {
        @NotNull(message = "componentId is required")
        private Long componentId;
        private BigDecimal amount;
        private BigDecimal percentage;
        private int sortOrder;
    }

}
