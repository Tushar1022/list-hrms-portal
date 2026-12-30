package com.hrms.lifecycle;

import com.hrms.common.BusinessException;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ProbationRecordService extends LifecycleCrudService<ProbationRecord> {

    private static final Set<String> STATUSES = Set.of("ON_TRACK", "EXTENDED", "CONFIRMED", "NOT_CONFIRMED");

    private final ProbationRecordRepository probationRepository;

    public ProbationRecordService(ProbationRecordRepository repository,
                                  EmployeeRepository employeeRepository,
                                  DataScopeHelper dataScopeHelper) {
        super(repository, ProbationRecord.class, "ProbationRecord", employeeRepository, dataScopeHelper);
        this.probationRepository = repository;
    }

    @Override
    protected Long employeeIdOf(ProbationRecord entity) {
        return entity.getEmployeeId();
    }

    @Override
    public ProbationRecord create(ProbationRecord entity) {
        validate(entity);
        normalizeStatus(entity);
        applyConfirmation(entity);
        return super.create(entity);
    }

    @Override
    public ProbationRecord update(Long id, ProbationRecord patch) {
        ProbationRecord existing = get(id);
        if (patch.getStatus() != null) {
            normalizeStatus(patch);
        }
        LocalDate startDate = patch.getStartDate() != null ? patch.getStartDate() : existing.getStartDate();
        LocalDate endDate = patch.getEndDate() != null ? patch.getEndDate() : existing.getEndDate();
        validateDates(startDate, endDate);
        applyConfirmation(patch);
        return super.update(id, patch);
    }

    @Transactional(readOnly = true)
    public List<ProbationRecord> getByEmployee(Long employeeId) {
        verifyScope(employeeId);
        return probationRepository.findByEmployeeIdOrderByStartDateDescIdDesc(employeeId);
    }

    private static void validate(ProbationRecord entity) {
        if (entity.getStartDate() == null) {
            throw new BusinessException("Probation start date is required");
        }
        validateDates(entity.getStartDate(), entity.getEndDate());
        if (entity.getExtensionMonths() != null && entity.getExtensionMonths() < 0) {
            throw new BusinessException("Extension months cannot be negative");
        }
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException("Probation end date cannot be before start date");
        }
    }

    private static void normalizeStatus(ProbationRecord entity) {
        String status = entity.getStatus().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(status)) {
            throw new BusinessException("Invalid probation status: " + status);
        }
        entity.setStatus(status);
    }

    private static void applyConfirmation(ProbationRecord entity) {
        if ("CONFIRMED".equals(entity.getStatus()) && entity.getConfirmedOn() == null) {
            entity.setConfirmedOn(LocalDate.now());
        }
    }
}
