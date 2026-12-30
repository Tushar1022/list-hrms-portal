package com.hrms.lifecycle;

import com.hrms.common.BusinessException;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class OnboardingTaskService extends LifecycleCrudService<OnboardingTask> {

    private static final Set<String> STATUSES = Set.of("PENDING", "IN_PROGRESS", "COMPLETED");

    private final OnboardingTaskRepository taskRepository;

    public OnboardingTaskService(OnboardingTaskRepository repository,
                                 EmployeeRepository employeeRepository,
                                 DataScopeHelper dataScopeHelper) {
        super(repository, OnboardingTask.class, "OnboardingTask", employeeRepository, dataScopeHelper);
        this.taskRepository = repository;
    }

    @Override
    protected Long employeeIdOf(OnboardingTask entity) {
        return entity.getEmployeeId();
    }

    @Override
    public OnboardingTask create(OnboardingTask entity) {
        if (entity.getTaskName() == null || entity.getTaskName().isBlank()) {
            throw new BusinessException("Task name is required");
        }
        normalizeStatus(entity);
        if ("COMPLETED".equals(entity.getStatus())) {
            entity.setCompletedAt(LocalDateTime.now());
            entity.setCompletedBy(currentActorId());
        }
        return super.create(entity);
    }

    @Override
    public OnboardingTask update(Long id, OnboardingTask patch) {
        OnboardingTask existing = get(id);
        if (patch.getStatus() != null) {
            normalizeStatus(patch);
            if ("COMPLETED".equals(patch.getStatus()) && !"COMPLETED".equals(existing.getStatus())) {
                patch.setCompletedAt(LocalDateTime.now());
                patch.setCompletedBy(currentActorId());
            }
        }
        return super.update(id, patch);
    }

    @Transactional(readOnly = true)
    public List<OnboardingTask> getByEmployee(Long employeeId) {
        verifyScope(employeeId);
        return taskRepository.findByEmployeeIdOrderByDueDateAscIdAsc(employeeId);
    }

    private static void normalizeStatus(OnboardingTask entity) {
        String status = entity.getStatus() == null ? "PENDING" : entity.getStatus().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(status)) {
            throw new BusinessException("Invalid onboarding task status: " + status);
        }
        entity.setStatus(status);
    }

    private static Long currentActorId() {
        var principal = UserDetailsServiceImpl.current();
        return principal.getEmployeeId() != null ? principal.getEmployeeId() : principal.getId();
    }
}
