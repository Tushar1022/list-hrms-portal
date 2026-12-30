package com.hrms.scheduler;

import com.hrms.audit.AuditService;
import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/scheduler")
public class SchedulerAdminController {

    private final HrmsAutomationScheduler scheduler;
    private final ScheduledJobLogRepository jobLogRepo;
    private final AuditService auditService;

    public SchedulerAdminController(HrmsAutomationScheduler scheduler,
                                    ScheduledJobLogRepository jobLogRepo,
                                    AuditService auditService) {
        this.scheduler = scheduler;
        this.jobLogRepo = jobLogRepo;
        this.auditService = auditService;
    }

    @GetMapping("/jobs")
    @RequirePermission("SYSTEM.JOB.VIEW")
    public ApiResponse<List<Map<String, Object>>> listJobs() {
        List<Map<String, Object>> out = scheduler.registeredJobs().stream().map(meta -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", meta.key());
            m.put("name", meta.name());
            m.put("cron", meta.cron());
            m.put("description", meta.description());
            m.put("category", meta.category() == null ? null : meta.category().name());
            jobLogRepo.findTopByJobKeyOrderByIdDesc(meta.key()).ifPresent(last -> {
                m.put("lastStatus", last.getStatus());
                m.put("lastRunAt", last.getStartedAt());
                m.put("lastDurationMs", last.getDurationMs());
                m.put("lastRecordsProcessed", last.getRecordsProcessed());
                m.put("lastSummary", last.getSummary());
                m.put("lastErrorMessage", last.getErrorMessage());
            });
            return m;
        }).toList();
        return ApiResponse.ok(out);
    }

    @GetMapping("/logs")
    @RequirePermission("SYSTEM.JOB.VIEW")
    public ApiResponse<PageResponse<ScheduledJobLog>> logs(@RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "25") int size) {
        Page<ScheduledJobLog> result = jobLogRepo.findAll(
                PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                        Sort.by(Sort.Direction.DESC, "id")));
        return ApiResponse.ok(toPageResponse(result));
    }

    @GetMapping("/runs")
    @RequirePermission("SYSTEM.JOB.VIEW")
    public ApiResponse<PageResponse<ScheduledJobLog>> runs(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size,
            @RequestParam(name = "jobKey", required = false) String jobKey,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "triggerType", required = false) String triggerType,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Specification<ScheduledJobLog> spec = buildFilter(jobKey, status, triggerType, from, to);
        Page<ScheduledJobLog> result = jobLogRepo.findAll(spec,
                PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                        Sort.by(Sort.Direction.DESC, "startedAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return ApiResponse.ok(toPageResponse(result));
    }

    @GetMapping("/summary")
    @RequirePermission("SYSTEM.JOB.VIEW")
    public ApiResponse<Map<String, Object>> summary() {
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("registeredJobs", scheduler.registeredJobs().size());
        out.put("totalRuns", jobLogRepo.count());
        out.put("successCount", jobLogRepo.count((r, q, cb) -> cb.equal(r.get("status"), "SUCCESS")));
        out.put("failureCount", jobLogRepo.count((r, q, cb) -> cb.equal(r.get("status"), "FAILED")));
        out.put("runningCount", jobLogRepo.count((r, q, cb) -> cb.equal(r.get("status"), "RUNNING")));
        out.put("last24hRuns", jobLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("startedAt"), since)));
        out.put("last24hFailures", jobLogRepo.count((r, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(r.get("startedAt"), since), cb.equal(r.get("status"), "FAILED"))));
        jobLogRepo.findTopByOrderByIdDesc().ifPresent(last -> {
            out.put("lastRunAt", last.getStartedAt());
            out.put("lastRunKey", last.getJobKey());
            out.put("lastRunStatus", last.getStatus());
            out.put("lastRunDurationMs", last.getDurationMs());
        });
        long total = ((Number) out.get("totalRuns")).longValue();
        long success = ((Number) out.get("successCount")).longValue();
        out.put("successRate", total == 0 ? 100.0 : Math.round((success * 1000.0) / total) / 10.0);
        out.put("generatedAt", LocalDateTime.now());
        return ApiResponse.ok(out);
    }

    @GetMapping("/status")
    @RequirePermission("SYSTEM.JOB.VIEW")
    public ApiResponse<Map<String, Object>> status() {
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        List<ScheduledJobLog> recent = jobLogRepo.findAll((r, q, cb) ->
                cb.greaterThanOrEqualTo(r.get("startedAt"), since));
        Set<String> failedJobKeys = new LinkedHashSet<>();
        for (ScheduledJobLog log : recent) {
            if ("FAILED".equalsIgnoreCase(log.getStatus())) failedJobKeys.add(log.getJobKey());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        ScheduledJobLog last = jobLogRepo.findTopByOrderByIdDesc().orElse(null);
        out.put("status", failedJobKeys.isEmpty() ? "UP" : "DEGRADED");
        out.put("healthy", failedJobKeys.isEmpty());
        out.put("registeredJobs", scheduler.registeredJobs().size());
        out.put("runsLast24h", recent.size());
        out.put("failedJobsLast24h", failedJobKeys.size());
        out.put("failedJobKeys", new ArrayList<>(failedJobKeys));
        out.put("lastRunAt", last == null ? null : last.getStartedAt());
        out.put("lastRunStatus", last == null ? null : last.getStatus());
        out.put("checkedAt", LocalDateTime.now());
        return ApiResponse.ok(out);
    }

    @PostMapping("/jobs/{jobKey}/run")
    @RequirePermission("SYSTEM.JOB.RUN")
    public ApiResponse<ScheduledJobLog> runNow(@PathVariable String jobKey) {
        auditService.logCurrent("SCHEDULER.MANUAL_RUN", "ScheduledJob", null, "Manually triggered job " + jobKey);
        return ApiResponse.ok("Job executed", scheduler.triggerManually(jobKey));
    }

    private Specification<ScheduledJobLog> buildFilter(String jobKey, String status, String triggerType,
                                                       LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (jobKey != null && !jobKey.isBlank()) predicates.add(cb.equal(root.get("jobKey"), jobKey.trim()));
            if (status != null && !status.isBlank()) predicates.add(cb.equal(root.get("status"), status.trim().toUpperCase(java.util.Locale.ROOT)));
            if (triggerType != null && !triggerType.isBlank()) predicates.add(cb.equal(root.get("triggerType"), triggerType.trim().toUpperCase(java.util.Locale.ROOT)));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("startedAt"), from.atStartOfDay()));
            if (to != null) predicates.add(cb.lessThan(root.get("startedAt"), to.plusDays(1).atStartOfDay()));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static PageResponse<ScheduledJobLog> toPageResponse(Page<ScheduledJobLog> result) {
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }
}
