package com.hrms.exitmanagement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ClearanceTaskRepository extends BaseRepository<ClearanceTask> {
    List<ClearanceTask> findByExitRequestIdOrderByIdAsc(Long exitRequestId);
}
