package com.hrms.lifecycle;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface OnboardingTaskRepository extends BaseRepository<OnboardingTask> {
    List<OnboardingTask> findByEmployeeIdOrderByDueDateAscIdAsc(Long employeeId);
}
