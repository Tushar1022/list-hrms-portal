package com.hrms.lifecycle;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface LifecycleEventRepository extends BaseRepository<LifecycleEvent> {
    List<LifecycleEvent> findByEmployeeIdOrderByEffectiveDateDescIdDesc(Long employeeId);
}
