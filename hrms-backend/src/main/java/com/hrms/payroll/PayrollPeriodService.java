package com.hrms.payroll;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.security.UserDetailsServiceImpl;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PayrollPeriodService extends CrudService<PayrollPeriod> {

    private static final Set<String> STATUSES = Set.of("OPEN", "REVIEW", "APPROVED", "FINALIZED", "LOCKED");
    private static final Set<String> TRANSITIONS = Set.of("OPEN", "REVIEW", "APPROVED", "FINALIZED", "LOCKED");

    private final PayrollPeriodRepository repository;
    private final AuditService audit;

    public PayrollPeriodService(PayrollPeriodRepository repository, AuditService audit) {
        super(repository, PayrollPeriod.class, "PayrollPeriod");
        this.repository = repository;
        this.audit = audit;
    }

    @Override
    @Transactional
    public PayrollPeriod create(PayrollPeriod entity) {
        validate(entity);
        repository.findByYearAndMonth(entity.getYear(), entity.getMonth()).ifPresent(existing -> {
            throw new BusinessException("Payroll period already exists for " + entity.getYear() + "-" + entity.getMonth());
        });
        if (entity.getStartDate() == null || entity.getEndDate() == null) {
            YearMonth ym = YearMonth.of(entity.getYear(), entity.getMonth());
            entity.setStartDate(ym.atDay(1));
            entity.setEndDate(ym.atEndOfMonth());
        }
        if (entity.getName() == null || entity.getName().isBlank()) {
            entity.setName(YearMonth.of(entity.getYear(), entity.getMonth()).getMonth().getDisplayName(
                    java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + entity.getYear());
        }
        entity.setOpenedBy(UserDetailsServiceImpl.current().getId());
        entity.setStatus("OPEN");
        return super.create(entity);
    }

    @Override
    @Transactional
    public PayrollPeriod update(Long id, PayrollPeriod patch) {
        PayrollPeriod existing = get(id);
        if ("LOCKED".equals(existing.getStatus())) {
            throw new BusinessException("Locked payroll periods cannot be modified");
        }
        if (patch.getYear() != 0 || patch.getMonth() != 0) {
            int year = patch.getYear() != 0 ? patch.getYear() : existing.getYear();
            int month = patch.getMonth() != 0 ? patch.getMonth() : existing.getMonth();
            validateYearMonth(year, month);
            PayrollPeriod duplicate = repository.findByYearAndMonth(year, month).orElse(null);
            if (duplicate != null && !duplicate.getId().equals(id)) {
                throw new BusinessException("Payroll period already exists for " + year + "-" + month);
            }
        }
        PayrollPeriod merged = new PayrollPeriod();
        merged.setYear(patch.getYear() != 0 ? patch.getYear() : existing.getYear());
        merged.setMonth(patch.getMonth() != 0 ? patch.getMonth() : existing.getMonth());
        merged.setName(patch.getName() != null ? patch.getName() : existing.getName());
        merged.setStartDate(patch.getStartDate() != null ? patch.getStartDate() : existing.getStartDate());
        merged.setEndDate(patch.getEndDate() != null ? patch.getEndDate() : existing.getEndDate());
        merged.setStatus(patch.getStatus() != null ? patch.getStatus() : existing.getStatus());
        validate(merged);
        if (patch.getStatus() != null && !patch.getStatus().equalsIgnoreCase(existing.getStatus())) {
            return changeStatus(id, patch.getStatus());
        }
        return super.update(id, patch);
    }

    @Override
    @Transactional
    public PayrollPeriod deactivate(Long id) {
        PayrollPeriod existing = get(id);
        if (!"OPEN".equals(existing.getStatus())) {
            throw new BusinessException("Only open payroll periods can be deactivated");
        }
        return super.deactivate(id);
    }

    @Transactional
    public PayrollPeriod changeStatus(Long id, String status) {
        PayrollPeriod period = get(id);
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!TRANSITIONS.contains(normalized)) {
            throw new BusinessException("Invalid payroll period status: " + status);
        }
        if ("LOCKED".equals(period.getStatus())) {
            throw new BusinessException("Locked payroll periods cannot be changed");
        }
        List<String> ordered = List.of("OPEN", "REVIEW", "APPROVED", "FINALIZED", "LOCKED");
        int currentIndex = ordered.indexOf(period.getStatus());
        int nextIndex = ordered.indexOf(normalized);
        if (nextIndex < currentIndex) {
            throw new BusinessException("Cannot move payroll period backwards from " + period.getStatus() + " to " + normalized);
        }
        if ("FINALIZED".equals(normalized) || "LOCKED".equals(normalized)) {
            period.setFinalizedAt(LocalDateTime.now());
        }
        period.setStatus(normalized);
        PayrollPeriod saved = repository.save(period);
        audit.logStatus("STATUS_" + normalized, "PAYROLL_PERIOD", id,
                "Payroll period " + period.getName() + " moved to " + normalized);
        return saved;
    }

    private void validate(PayrollPeriod entity) {
        validateYearMonth(entity.getYear(), entity.getMonth());
        if (entity.getStartDate() == null || entity.getEndDate() == null) {
            throw new BusinessException("startDate and endDate are required");
        }
        if (entity.getEndDate().isBefore(entity.getStartDate())) {
            throw new BusinessException("endDate cannot be before startDate");
        }
        String status = entity.getStatus() == null ? "OPEN" : entity.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(status)) throw new BusinessException("Invalid payroll period status: " + status);
        entity.setStatus(status);
    }

    private void validateYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new BusinessException("Invalid payroll period year/month");
        }
    }

    @Getter
    @Setter
    public static class StatusRequest {
        @NotBlank(message = "status is required")
        private String status;
    }
}
