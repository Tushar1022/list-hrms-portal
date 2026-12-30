package com.hrms.leave;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class LeaveTypeService extends CrudService<LeaveType> {

    private final LeaveTypeRepository leaveTypeRepository;

    public LeaveTypeService(LeaveTypeRepository leaveTypeRepository) {
        super(leaveTypeRepository, LeaveType.class, "LeaveType");
        this.leaveTypeRepository = leaveTypeRepository;
    }

    @Override
    @Transactional
    public LeaveType create(LeaveType entity) {
        validate(entity);
        ensureUniqueCode(null, entity.getCode());
        return super.create(entity);
    }

    @Override
    @Transactional
    public LeaveType update(Long id, LeaveType patch) {
        LeaveType existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        ensureUniqueCode(id, existing.getCode());
        LeaveType saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    private void ensureUniqueCode(Long id, String code) {
        leaveTypeRepository.findByCodeIgnoreCase(code.trim())
                .filter(existing -> id == null || !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BusinessException("Leave type code already exists: " + code);
                });
    }

    private static void validate(LeaveType type) {
        if (type.getCode() == null || type.getCode().isBlank()) {
            throw new BusinessException("Leave type code is required");
        }
        if (type.getName() == null || type.getName().isBlank()) {
            throw new BusinessException("Leave type name is required");
        }
        if (type.getMaxDaysPerYear() < 0 || type.getCarryForwardMaxDays() < 0) {
            throw new BusinessException("Leave day limits cannot be negative");
        }
        if (type.getAccrualRatePerMonth() != null
                && type.getAccrualRatePerMonth().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("accrualRatePerMonth cannot be negative");
        }
        if (type.getGenderRestriction() != null && !type.getGenderRestriction().isBlank()
                && !java.util.Set.of("ANY", "MALE", "FEMALE").contains(type.getGenderRestriction().toUpperCase())) {
            throw new BusinessException("Invalid genderRestriction: " + type.getGenderRestriction());
        }
    }
}
