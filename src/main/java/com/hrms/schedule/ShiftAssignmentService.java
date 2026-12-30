package com.hrms.schedule;

import com.hrms.common.*;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
public class ShiftAssignmentService extends CrudService<ShiftAssignment> {

    public static final String VIEW_TEAM = "SCHEDULE.VIEW.TEAM";

    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftRepository shiftRepository;
    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;

    public ShiftAssignmentService(ShiftAssignmentRepository shiftAssignmentRepository,
                                  ShiftRepository shiftRepository,
                                  EmployeeRepository employeeRepository,
                                  DataScopeHelper dataScopeHelper) {
        super(shiftAssignmentRepository, ShiftAssignment.class, "ShiftAssignment");
        this.shiftAssignmentRepository = shiftAssignmentRepository;
        this.shiftRepository = shiftRepository;
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Override
    @Transactional
    public ShiftAssignment create(ShiftAssignment entity) {
        validate(entity);
        if (entity.getAssignedBy() == null) {
            entity.setAssignedBy(com.hrms.security.UserDetailsServiceImpl.current().getId());
        }
        return super.create(entity);
    }

    @Override
    @Transactional
    public ShiftAssignment update(Long id, ShiftAssignment patch) {
        ShiftAssignment existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        ShiftAssignment saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<ShiftAssignment> listScoped(String search, Map<String, String> filters,
                                                    Boolean activeOnly, String dateField,
                                                    LocalDate fromDate, LocalDate toDate,
                                                    int page, int size, String sortBy, String sortDir) {
        Specification<ShiftAssignment> spec = scopedSpec(search, filters, activeOnly, dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "effectiveDate"));
        Page<ShiftAssignment> result = shiftAssignmentRepository.findAll(spec, pageable);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public ShiftAssignment getScoped(Long id) {
        ShiftAssignment assignment = get(id);
        verifyScope(assignment.getEmployeeId());
        return assignment;
    }

    public void verifyScope(Long employeeId) {
        com.hrms.security.UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) return;
        dataScopeHelper.verifyEmployeeAccess(VIEW_TEAM, employeeId);
    }

    private Specification<ShiftAssignment> scopedSpec(String search, Map<String, String> filters,
                                                      Boolean activeOnly, String dateField,
                                                      LocalDate fromDate, LocalDate toDate) {
        Specification<ShiftAssignment> spec = SpecificationBuilder.build(ShiftAssignment.class, search,
                filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(VIEW_TEAM);
        if (allowed == null) return spec;
        Set<Long> scoped = new HashSet<>(allowed);
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        if (ownId != null) scoped.add(ownId);
        if (scoped.isEmpty()) return spec.and((root, query, cb) -> cb.disjunction());
        Set<Long> finalScope = scoped;
        return spec.and((root, query, cb) -> root.get("employeeId").in(finalScope));
    }

    private void validate(ShiftAssignment assignment) {
        if (assignment.getEmployeeId() == null || !employeeRepository.existsById(assignment.getEmployeeId())) {
            throw new BusinessException("Valid employeeId is required");
        }
        if (assignment.getShiftId() == null || !shiftRepository.existsById(assignment.getShiftId())) {
            throw new BusinessException("Valid shiftId is required");
        }
        if (assignment.getEffectiveDate() == null) {
            throw new BusinessException("effectiveDate is required");
        }
        if (assignment.getEndDate() != null && assignment.getEndDate().isBefore(assignment.getEffectiveDate())) {
            throw new BusinessException("endDate cannot be before effectiveDate");
        }
        String status = assignment.getStatus() == null || assignment.getStatus().isBlank()
                ? "ACTIVE" : assignment.getStatus().toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("ACTIVE", "ENDED").contains(status)) {
            throw new BusinessException("Invalid shift assignment status: " + status);
        }
        assignment.setStatus(status);
    }
}
