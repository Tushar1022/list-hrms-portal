package com.hrms.attendance;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

@Service
public class AttendancePolicyService extends CrudService<AttendancePolicy> {

    private final AttendancePolicyRepository attendancePolicyRepository;

    public AttendancePolicyService(AttendancePolicyRepository attendancePolicyRepository) {
        super(attendancePolicyRepository, AttendancePolicy.class, "AttendancePolicy");
        this.attendancePolicyRepository = attendancePolicyRepository;
    }

    @Override
    @Transactional
    public AttendancePolicy create(AttendancePolicy entity) {
        validate(entity);
        ensureUniqueName(null, entity.getName());
        return super.create(entity);
    }

    @Override
    @Transactional
    public AttendancePolicy update(Long id, AttendancePolicy patch) {
        AttendancePolicy existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        ensureUniqueName(id, existing.getName());
        AttendancePolicy saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    private void validate(AttendancePolicy policy) {
        if (policy.getName() == null || policy.getName().isBlank()) {
            throw new BusinessException("Policy name is required");
        }
        parseTime(policy.getShiftStartTime(), "shiftStartTime");
        parseTime(policy.getShiftEndTime(), "shiftEndTime");
        if (policy.getGraceMinutes() < 0) {
            throw new BusinessException("graceMinutes cannot be negative");
        }
        if (policy.getMinWorkHours() != null && policy.getMinWorkHours().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("minWorkHours cannot be negative");
        }
    }

    private void ensureUniqueName(Long id, String name) {
        Optional<AttendancePolicy> existing = attendancePolicyRepository.findAll().stream()
                .filter(policy -> name.equalsIgnoreCase(policy.getName()))
                .filter(policy -> id == null || !policy.getId().equals(id))
                .findFirst();
        if (existing.isPresent()) {
            throw new BusinessException("Attendance policy name already exists: " + name);
        }
    }

    private static void parseTime(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(field + " is required");
        }
        try {
            LocalTime.parse(value.toUpperCase(Locale.ROOT));
        } catch (DateTimeParseException ex) {
            throw new BusinessException(field + " must be in HH:mm format");
        }
    }
}
