package com.hrms.payroll;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class EmployeeSalaryService extends CrudService<EmployeeSalary> {

    private final EmployeeSalaryRepository repository;
    private final SalaryStructureRepository structureRepository;
    private final AuditService audit;

    public EmployeeSalaryService(EmployeeSalaryRepository repository,
                                 SalaryStructureRepository structureRepository,
                                 AuditService audit) {
        super(repository, EmployeeSalary.class, "EmployeeSalary");
        this.repository = repository;
        this.structureRepository = structureRepository;
        this.audit = audit;
    }

    @Override
    @Transactional
    public EmployeeSalary create(EmployeeSalary entity) {
        validate(entity);
        if (!structureRepository.existsById(entity.getStructureId())) {
            throw new ResourceNotFoundException("SalaryStructure", entity.getStructureId());
        }
        if ("ACTIVE".equals(entity.getStatus())) {
            endExistingActiveRecords(entity.getEmployeeId(), entity.getEffectiveFrom(), null);
        }
        EmployeeSalary saved = super.create(entity);
        audit.logSensitiveAccess(currentActor(), "EMPLOYEE_SALARY", saved.getId(),
                "grossSalary,bankAccountSnapshot,structureId", "Created employee salary record");
        return saved;
    }

    @Override
    @Transactional
    public EmployeeSalary update(Long id, EmployeeSalary patch) {
        EmployeeSalary existing = get(id);
        EmployeeSalary merged = new EmployeeSalary();
        merged.setEmployeeId(patch.getEmployeeId() != null ? patch.getEmployeeId() : existing.getEmployeeId());
        merged.setStructureId(patch.getStructureId() != null ? patch.getStructureId() : existing.getStructureId());
        merged.setEffectiveFrom(patch.getEffectiveFrom() != null ? patch.getEffectiveFrom() : existing.getEffectiveFrom());
        merged.setEffectiveTo(patch.getEffectiveTo() != null ? patch.getEffectiveTo() : existing.getEffectiveTo());
        merged.setGrossSalary(patch.getGrossSalary() != null ? patch.getGrossSalary() : existing.getGrossSalary());
        merged.setStatus(patch.getStatus() != null ? patch.getStatus() : existing.getStatus());
        validate(merged);
        if (!structureRepository.existsById(merged.getStructureId())) {
            throw new ResourceNotFoundException("SalaryStructure", merged.getStructureId());
        }
        if ("ACTIVE".equals(merged.getStatus())) {
            endExistingActiveRecords(merged.getEmployeeId(), merged.getEffectiveFrom(), id);
        }
        EmployeeSalary saved = super.update(id, patch);
        audit.logSensitiveAccess(currentActor(), "EMPLOYEE_SALARY", saved.getId(),
                "grossSalary,bankAccountSnapshot,structureId", "Updated employee salary record");
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> mySalary() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("No employee is linked to your account");
        EmployeeSalary salary = repository.findFirstByEmployeeIdAndStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromDescIdDesc(
                employeeId, "ACTIVE", LocalDate.now()).orElse(null);
        if (salary == null) {
            salary = repository.findByEmployeeIdOrderByEffectiveFromDesc(employeeId).stream().findFirst().orElse(null);
        }
        String actor = principal.getUsername();
        audit.logSensitiveAccess(actor, "EMPLOYEE_SALARY", salary == null ? employeeId : salary.getId(),
                "grossSalary,structureId,effectiveFrom,effectiveTo,status", "Self-service view of own salary");
        Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("employeeId", employeeId);
        if (salary == null) {
            view.put("record", null);
            view.put("bankAccountSnapshot", null);
            return view;
        }
        view.put("record", salary);
        view.put("bankAccountSnapshot", mask(salary.getBankAccountSnapshot()));
        return view;
    }

    @Transactional(readOnly = true)
    public List<EmployeeSalary> activeForEmployees(List<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) return List.of();
        return repository.findByEmployeeIdInAndStatus(employeeIds, "ACTIVE");
    }

    private void endExistingActiveRecords(Long employeeId, LocalDate effectiveFrom, Long excludeId) {
        for (EmployeeSalary existing : repository.findByEmployeeIdOrderByEffectiveFromDesc(employeeId)) {
            if (excludeId != null && excludeId.equals(existing.getId())) continue;
            if ("ACTIVE".equals(existing.getStatus())) {
                existing.setStatus("ENDED");
                if (effectiveFrom != null && (existing.getEffectiveTo() == null || existing.getEffectiveTo().isAfter(effectiveFrom.minusDays(1)))) {
                    existing.setEffectiveTo(effectiveFrom.minusDays(1));
                }
                repository.save(existing);
            }
        }
    }

    private void validate(EmployeeSalary entity) {
        if (entity.getEmployeeId() == null) throw new BusinessException("employeeId is required");
        if (entity.getStructureId() == null) throw new BusinessException("structureId is required");
        if (entity.getEffectiveFrom() == null) throw new BusinessException("effectiveFrom is required");
        if (entity.getEffectiveTo() != null && entity.getEffectiveTo().isBefore(entity.getEffectiveFrom())) {
            throw new BusinessException("effectiveTo cannot be before effectiveFrom");
        }
        if (entity.getGrossSalary() != null && entity.getGrossSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("grossSalary cannot be negative");
        }
        if (entity.getGrossSalary() != null) {
            entity.setGrossSalary(entity.getGrossSalary().setScale(2, RoundingMode.HALF_UP));
        }
        String status = entity.getStatus() == null ? "ACTIVE" : entity.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "ENDED").contains(status)) throw new BusinessException("status must be ACTIVE or ENDED");
        entity.setStatus(status);
    }

    private static String mask(String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        if (trimmed.length() <= 4) return "*".repeat(trimmed.length());
        return "*".repeat(trimmed.length() - 4) + trimmed.substring(trimmed.length() - 4);
    }

    private static String currentActor() {
        try {
            return UserDetailsServiceImpl.current().getUsername();
        } catch (Exception ex) {
            return com.hrms.common.BaseEntity.currentActor();
        }
    }
}
