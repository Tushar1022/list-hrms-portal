package com.hrms.scheduler;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "scheduled_job_logs", indexes = {
        @Index(name = "idx_job_key", columnList = "job_key"),
        @Index(name = "idx_job_started", columnList = "started_at")
})
@Getter
@Setter
public class ScheduledJobLog extends BaseEntity {

    @Column(name = "job_key", nullable = false, length = 80)
    private String jobKey;

    @Column(name = "job_name", nullable = false, length = 160)
    private String jobName;

    @Column(name = "trigger_type", nullable = false, length = 20)
    private String triggerType = "CRON";

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "duration_ms")
    private long durationMs;

    @Column(nullable = false, length = 20)
    private String status = "RUNNING";

    @Column(name = "records_processed")
    private int recordsProcessed;

    @Column(length = 1000)
    private String summary;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;
}
