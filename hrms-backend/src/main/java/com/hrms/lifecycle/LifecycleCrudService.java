package com.hrms.lifecycle;

import com.hrms.common.BaseEntity;
import com.hrms.common.BaseRepository;
import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.common.PageResponse;
import com.hrms.common.SpecificationBuilder;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public abstract class LifecycleCrudService<E extends BaseEntity> extends CrudService<E> {

    protected static final String SCOPE_PERMISSION = "LIFECYCLE.VIEW.DEPARTMENT";

    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;

    protected LifecycleCrudService(BaseRepository<E> repository, Class<E> entityClass, String entityType,
                                   EmployeeRepository employeeRepository, DataScopeHelper dataScopeHelper) {
        super(repository, entityClass, entityType);
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    protected abstract Long employeeIdOf(E entity);

    protected void validateEmployee(Long employeeId) {
        if (employeeId == null || !employeeRepository.existsById(employeeId)) {
            throw new BusinessException("Employee not found");
        }
        verifyScope(employeeId);
    }

    protected void verifyScope(Long employeeId) {
        if (employeeId == null) {
            return;
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId.equals(principal.getEmployeeId())) {
            return;
        }
        if (principal.hasAnyPermission("PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE", "LIFECYCLE.VIEW.ALL")) {
            return;
        }
        dataScopeHelper.verifyEmployeeAccess(SCOPE_PERMISSION, employeeId);
    }

    protected Set<Long> scopedEmployeeIds() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.hasAnyPermission("PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE", "LIFECYCLE.VIEW.ALL")) {
            return null;
        }
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(SCOPE_PERMISSION);
        if (allowed == null) {
            return null;
        }
        Set<Long> scoped = new HashSet<>(allowed);
        if (principal.getEmployeeId() != null) {
            scoped.add(principal.getEmployeeId());
        }
        return scoped;
    }

    protected Specification<E> scopedSpecification(String search, Map<String, String> filters, Boolean activeOnly,
                                                    String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<E> spec = SpecificationBuilder.build(entityClass, search, filters, activeOnly,
                dateField, fromDate, toDate);
        Set<Long> ids = scopedEmployeeIds();
        if (ids == null) {
            return spec;
        }
        if (ids.isEmpty()) {
            return spec.and((root, query, cb) -> cb.disjunction());
        }
        return spec.and((root, query, cb) -> root.get("employeeId").in(ids));
    }

    @Override
    public PageResponse<E> list(String search, Map<String, String> filters, Boolean activeOnly,
                                String dateField, LocalDate fromDate, LocalDate toDate,
                                int page, int size, String sortBy, String sortDir) {
        String safeSort = sortBy != null && !sortBy.isBlank() ? sortBy : "id";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(direction, safeSort));
        Page<E> result = repository.findAll(scopedSpecification(search, filters, activeOnly,
                dateField, fromDate, toDate), pageable);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Override
    public E get(Long id) {
        E entity = super.get(id);
        verifyScope(employeeIdOf(entity));
        return entity;
    }

    @Override
    public E create(E entity) {
        validateEmployee(employeeIdOf(entity));
        return super.create(entity);
    }

    @Override
    public E update(Long id, E patch) {
        E existing = get(id);
        if (employeeIdOf(patch) != null && !employeeIdOf(patch).equals(employeeIdOf(existing))) {
            validateEmployee(employeeIdOf(patch));
        }
        return super.update(id, patch);
    }

    @Override
    public E deactivate(Long id) {
        get(id);
        return super.deactivate(id);
    }
}
