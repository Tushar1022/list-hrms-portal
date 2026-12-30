package com.hrms.leave;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeavePolicyService extends CrudService<LeavePolicy> {

    private final LeaveTypeRepository leaveTypeRepository;

    public LeavePolicyService(LeavePolicyRepository repository, LeaveTypeRepository leaveTypeRepository) {
        super(repository, LeavePolicy.class, "LeavePolicy");
        this.leaveTypeRepository = leaveTypeRepository;
    }

    @Override
    @Transactional
    public LeavePolicy create(LeavePolicy entity) {
        validate(entity);
        return super.create(entity);
    }

    @Override
    @Transactional
    public LeavePolicy update(Long id, LeavePolicy patch) {
        LeavePolicy existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        LeavePolicy saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    private void validate(LeavePolicy policy) {
        if (policy.getName() == null || policy.getName().isBlank()) {
            throw new BusinessException("Leave policy name is required");
        }
        if (policy.getLeaveTypeId() == null) {
            throw new BusinessException("leaveTypeId is required");
        }
        if (!leaveTypeRepository.existsById(policy.getLeaveTypeId())) {
            throw new ResourceNotFoundException("LeaveType", policy.getLeaveTypeId());
        }
        if (policy.getMinServiceMonths() < 0 || policy.getAdvanceNoticeDays() < 0
                || policy.getMaxConsecutiveDays() < 0) {
            throw new BusinessException("Leave policy limits cannot be negative");
        }
    }
}
