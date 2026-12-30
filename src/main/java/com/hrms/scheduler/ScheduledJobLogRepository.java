package com.hrms.scheduler;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface ScheduledJobLogRepository extends BaseRepository<ScheduledJobLog> {
    Optional<ScheduledJobLog> findTopByJobKeyOrderByIdDesc(String jobKey);

    Optional<ScheduledJobLog> findTopByOrderByIdDesc();
}
