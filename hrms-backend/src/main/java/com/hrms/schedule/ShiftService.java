package com.hrms.schedule;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

@Service
public class ShiftService extends CrudService<Shift> {

    private final ShiftRepository shiftRepository;

    public ShiftService(ShiftRepository shiftRepository) {
        super(shiftRepository, Shift.class, "Shift");
        this.shiftRepository = shiftRepository;
    }

    @Override
    @Transactional
    public Shift create(Shift entity) {
        validate(entity);
        ensureUniqueCode(null, entity.getCode());
        return super.create(entity);
    }

    @Override
    @Transactional
    public Shift update(Long id, Shift patch) {
        Shift existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        ensureUniqueCode(id, existing.getCode());
        Shift saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    private void ensureUniqueCode(Long id, String code) {
        shiftRepository.findByCodeIgnoreCase(code.trim())
                .filter(existing -> id == null || !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BusinessException("Shift code already exists: " + code);
                });
    }

    private static void validate(Shift shift) {
        if (shift.getCode() == null || shift.getCode().isBlank()) {
            throw new BusinessException("Shift code is required");
        }
        if (shift.getName() == null || shift.getName().isBlank()) {
            throw new BusinessException("Shift name is required");
        }
        parseTime(shift.getStartTime(), "startTime");
        parseTime(shift.getEndTime(), "endTime");
        if (shift.getWorkingHours() != null
                && shift.getWorkingHours().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("workingHours cannot be negative");
        }
    }

    private static void parseTime(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(field + " is required");
        }
        try {
            LocalTime.parse(value);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(field + " must be in HH:mm format");
        }
    }
}
