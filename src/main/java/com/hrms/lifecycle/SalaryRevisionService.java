package com.hrms.lifecycle;

import com.hrms.common.BusinessException;
import com.hrms.common.PageResponse;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SalaryRevisionService extends LifecycleCrudService<SalaryRevision> {

    private static final Set<String> STATUSES = Set.of("PENDING", "APPROVED", "REJECTED", "EFFECTIVE");
    private static final String FIELDS_ACCESSED = "previousSalary,revisedSalary,percentage";

    private final SalaryRevisionRepository revisionRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;

    public SalaryRevisionService(SalaryRevisionRepository repository,
                                 EmployeeRepository employeeRepository,
                                 DataScopeHelper dataScopeHelper,
                                 UserAccountRepository userAccountRepository,
                                 NotificationService notificationService) {
        super(repository, SalaryRevision.class, "SalaryRevision", employeeRepository, dataScopeHelper);
        this.revisionRepository = repository;
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
    }

    @Override
    protected Long employeeIdOf(SalaryRevision entity) {
        return entity.getEmployeeId();
    }

    public boolean canViewAmounts() {
        return UserDetailsServiceImpl.current().hasAnyPermission("PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE");
    }

    @Override
    @Transactional
    public SalaryRevision create(SalaryRevision entity) {
        if (entity.getEffectiveDate() == null) {
            throw new BusinessException("Effective date is required");
        }
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("PENDING");
        }
        normalizeStatus(entity);
        applyDerived(entity, null);
        SalaryRevision saved = super.create(entity);
        notifyIfApproved(saved);
        return saved;
    }

    @Override
    @Transactional
    public SalaryRevision update(Long id, SalaryRevision patch) {
        SalaryRevision existing = super.get(id);
        if (patch.getStatus() != null) {
            normalizeStatus(patch);
        }
        applyDerived(patch, existing);
        SalaryRevision saved = super.update(id, patch);
        notifyIfApproved(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getView(Long id) {
        SalaryRevision entity = super.get(id);
        boolean full = canViewAmounts();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        auditService.logSensitiveAccess(principal.getUsername(), "SALARY_REVISION", id, FIELDS_ACCESSED,
                "Salary revision view" + (full ? " (full access)" : " (amounts masked)"));
        return toView(entity, full);
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listView(String search, Map<String, String> filters,
                                                      Boolean activeOnly, String dateField,
                                                      LocalDate fromDate, LocalDate toDate,
                                                      int page, int size, String sortBy, String sortDir) {
        PageResponse<SalaryRevision> result = super.list(search, filters, activeOnly, dateField,
                fromDate, toDate, page, size, sortBy, sortDir);
        boolean full = canViewAmounts();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        auditService.logSensitiveAccess(principal.getUsername(), "SALARY_REVISION", null, FIELDS_ACCESSED,
                "Salary revision list view (" + result.getContent().size() + " records"
                        + (full ? ", full access" : ", amounts masked") + ")");
        return new PageResponse<>(result.getContent().stream().map(entity -> toView(entity, full)).toList(),
                result.getPage(), result.getSize(), result.getTotalElements(), result.getTotalPages(),
                result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getByEmployee(Long employeeId) {
        verifyScope(employeeId);
        boolean full = canViewAmounts();
        List<SalaryRevision> revisions = revisionRepository.findByEmployeeIdOrderByEffectiveDateDescIdDesc(employeeId);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        auditService.logSensitiveAccess(principal.getUsername(), "SALARY_REVISION", employeeId, FIELDS_ACCESSED,
                "Employee salary revision history" + (full ? " (full access)" : " (amounts masked)"));
        return revisions.stream().map(entity -> toView(entity, full)).toList();
    }

    private Map<String, Object> toView(SalaryRevision entity, boolean full) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", entity.getId());
        view.put("employeeId", entity.getEmployeeId());
        view.put("effectiveDate", entity.getEffectiveDate());
        view.put("previousSalary", full ? entity.getPreviousSalary() : null);
        view.put("revisedSalary", full ? entity.getRevisedSalary() : null);
        view.put("percentage", full ? entity.getPercentage() : null);
        view.put("amountsMasked", !full);
        view.put("reason", entity.getReason());
        view.put("approvedBy", entity.getApprovedBy());
        view.put("approvalDate", entity.getApprovalDate());
        view.put("status", entity.getStatus());
        view.put("active", entity.isActive());
        view.put("createdAt", entity.getCreatedAt());
        view.put("updatedAt", entity.getUpdatedAt());
        return view;
    }

    private static void normalizeStatus(SalaryRevision entity) {
        String status = entity.getStatus().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(status)) {
            throw new BusinessException("Invalid salary revision status: " + status);
        }
        entity.setStatus(status);
    }

    private static void applyDerived(SalaryRevision patch, SalaryRevision existing) {
        BigDecimal previous = patch.getPreviousSalary() != null ? patch.getPreviousSalary()
                : (existing == null ? null : existing.getPreviousSalary());
        BigDecimal revised = patch.getRevisedSalary() != null ? patch.getRevisedSalary()
                : (existing == null ? null : existing.getRevisedSalary());
        if (previous != null && previous.signum() < 0) {
            throw new BusinessException("Previous salary cannot be negative");
        }
        if (revised != null && revised.signum() < 0) {
            throw new BusinessException("Revised salary cannot be negative");
        }
        if (patch.getPercentage() == null && previous != null && revised != null
                && (patch.getPreviousSalary() != null || patch.getRevisedSalary() != null || existing == null)) {
            if (previous.compareTo(BigDecimal.ZERO) != 0) {
                patch.setPercentage(revised.subtract(previous)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(previous, 2, RoundingMode.HALF_UP));
            }
        }
        String status = patch.getStatus() != null ? patch.getStatus()
                : (existing == null ? "PENDING" : existing.getStatus());
        if ("APPROVED".equals(status)) {
            if (patch.getApprovalDate() == null) {
                patch.setApprovalDate(LocalDate.now());
            }
            if (patch.getApprovedBy() == null) {
                patch.setApprovedBy(UserDetailsServiceImpl.current().getId());
            }
        }
    }

    private void notifyIfApproved(SalaryRevision saved) {
        if (!"APPROVED".equals(saved.getStatus())) {
            return;
        }
        userAccountRepository.findByEmployeeId(saved.getEmployeeId()).ifPresent(account ->
                notificationService.notify(account.getId(), "LIFECYCLE", "Salary revision approved",
                        "Your salary revision effective " + saved.getEffectiveDate() + " has been approved.",
                        "/lifecycle/salary-revisions/" + saved.getId()));
    }
}
