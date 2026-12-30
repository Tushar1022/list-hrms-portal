package com.hrms.lifecycle;

import com.hrms.common.BusinessException;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class LifecycleEventService extends LifecycleCrudService<LifecycleEvent> {

    private static final Set<String> EVENT_TYPES = Set.of("ONBOARDING", "PROBATION", "CONFIRMATION",
            "TRANSFER", "PROMOTION", "DESIGNATION_CHANGE", "SALARY_REVISION", "RESIGNATION", "EXIT");

    private final LifecycleEventRepository eventRepository;

    public LifecycleEventService(LifecycleEventRepository repository,
                                 EmployeeRepository employeeRepository,
                                 DataScopeHelper dataScopeHelper) {
        super(repository, LifecycleEvent.class, "LifecycleEvent", employeeRepository, dataScopeHelper);
        this.eventRepository = repository;
    }

    @Override
    protected Long employeeIdOf(LifecycleEvent entity) {
        return entity.getEmployeeId();
    }

    @Override
    public LifecycleEvent create(LifecycleEvent entity) {
        validateType(entity.getEventType());
        if (entity.getEventType() != null) {
            entity.setEventType(entity.getEventType().toUpperCase(Locale.ROOT));
        }
        if (entity.getEffectiveDate() == null) {
            throw new BusinessException("Effective date is required");
        }
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("COMPLETED");
        }
        return super.create(entity);
    }

    @Override
    public LifecycleEvent update(Long id, LifecycleEvent patch) {
        if (patch.getEventType() != null) {
            validateType(patch.getEventType());
            patch.setEventType(patch.getEventType().toUpperCase(Locale.ROOT));
        }
        return super.update(id, patch);
    }

    @Transactional(readOnly = true)
    public List<LifecycleEvent> getByEmployee(Long employeeId) {
        verifyScope(employeeId);
        return eventRepository.findByEmployeeIdOrderByEffectiveDateDescIdDesc(employeeId);
    }

    private static void validateType(String eventType) {
        if (eventType == null || !EVENT_TYPES.contains(eventType.toUpperCase(Locale.ROOT))) {
            throw new BusinessException("Invalid lifecycle event type");
        }
    }
}
