package com.hrms.schedule;

import com.hrms.common.*;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class WorkScheduleService extends CrudService<WorkSchedule> {

    public static final String VIEW_TEAM = "SCHEDULE.VIEW.TEAM";
    private static final Set<String> VALID_PATTERNS = Set.of("FIVE_DAYS", "ROTATIONAL", "CUSTOM");

    private final WorkScheduleRepository workScheduleRepository;
    private final ShiftRepository shiftRepository;
    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;

    public WorkScheduleService(WorkScheduleRepository workScheduleRepository,
                               ShiftRepository shiftRepository,
                               EmployeeRepository employeeRepository,
                               DataScopeHelper dataScopeHelper) {
        super(workScheduleRepository, WorkSchedule.class, "WorkSchedule");
        this.workScheduleRepository = workScheduleRepository;
        this.shiftRepository = shiftRepository;
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Override
    @Transactional
    public WorkSchedule create(WorkSchedule entity) {
        validate(entity);
        return super.create(entity);
    }

    @Override
    @Transactional
    public WorkSchedule update(Long id, WorkSchedule patch) {
        WorkSchedule existing = get(id);
        copyNonNull(patch, existing);
        validate(existing);
        WorkSchedule saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<WorkSchedule> listScoped(String search, Map<String, String> filters,
                                                 Boolean activeOnly, String dateField,
                                                 LocalDate fromDate, LocalDate toDate,
                                                 int page, int size, String sortBy, String sortDir) {
        Specification<WorkSchedule> spec = scopedSpec(search, filters, activeOnly, dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "effectiveFrom"));
        Page<WorkSchedule> result = workScheduleRepository.findAll(spec, pageable);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public WorkSchedule getScoped(Long id) {
        WorkSchedule schedule = get(id);
        verifyScope(schedule.getEmployeeId());
        return schedule;
    }

    public void verifyScope(Long employeeId) {
        UserPrincipal principal = com.hrms.security.UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) return;
        dataScopeHelper.verifyEmployeeAccess(VIEW_TEAM, employeeId);
    }

    private Specification<WorkSchedule> scopedSpec(String search, Map<String, String> filters,
                                                   Boolean activeOnly, String dateField,
                                                   LocalDate fromDate, LocalDate toDate) {
        Specification<WorkSchedule> spec = SpecificationBuilder.build(WorkSchedule.class, search,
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

    private void validate(WorkSchedule schedule) {
        if (schedule.getEmployeeId() == null || !employeeRepository.existsById(schedule.getEmployeeId())) {
            throw new BusinessException("Valid employeeId is required");
        }
        if (schedule.getEffectiveFrom() == null) {
            throw new BusinessException("effectiveFrom is required");
        }
        if (schedule.getShiftId() == null || !shiftRepository.existsById(schedule.getShiftId())) {
            throw new BusinessException("Valid shiftId is required");
        }
        if (schedule.getEffectiveTo() != null && schedule.getEffectiveTo().isBefore(schedule.getEffectiveFrom())) {
            throw new BusinessException("effectiveTo cannot be before effectiveFrom");
        }
        String pattern = schedule.getPattern() == null || schedule.getPattern().isBlank()
                ? "FIVE_DAYS" : schedule.getPattern().toUpperCase(Locale.ROOT);
        schedule.setPattern(pattern);
        if (!VALID_PATTERNS.contains(pattern)) {
            throw new BusinessException("Invalid schedule pattern: " + pattern);
        }
    }
}
