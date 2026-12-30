package com.hrms.lifecycle;

import com.hrms.common.ApiResponse;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.RequirePermission;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/lifecycle")
public class LifecycleTimelineController {

    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;
    private final OnboardingTaskService onboardingTaskService;
    private final ProbationRecordService probationRecordService;
    private final LifecycleEventService lifecycleEventService;
    private final SalaryRevisionService salaryRevisionService;

    public LifecycleTimelineController(EmployeeRepository employeeRepository,
                                       DataScopeHelper dataScopeHelper,
                                       OnboardingTaskService onboardingTaskService,
                                       ProbationRecordService probationRecordService,
                                       LifecycleEventService lifecycleEventService,
                                       SalaryRevisionService salaryRevisionService) {
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
        this.onboardingTaskService = onboardingTaskService;
        this.probationRecordService = probationRecordService;
        this.lifecycleEventService = lifecycleEventService;
        this.salaryRevisionService = salaryRevisionService;
    }

    @GetMapping("/employee/{employeeId}/timeline")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT"})
    public ApiResponse<Map<String, Object>> timeline(@PathVariable Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        if (!employeeId.equals(UserDetailsServiceImpl.current().getEmployeeId())) {
            dataScopeHelper.verifyEmployeeAccess("LIFECYCLE.VIEW.DEPARTMENT", employeeId);
        }
        List<OnboardingTask> tasks = onboardingTaskService.getByEmployee(employeeId);
        List<ProbationRecord> probation = probationRecordService.getByEmployee(employeeId);
        List<LifecycleEvent> events = lifecycleEventService.getByEmployee(employeeId);
        List<Map<String, Object>> revisions = salaryRevisionService.getByEmployee(employeeId);

        List<Map<String, Object>> timeline = new ArrayList<>();
        tasks.forEach(task -> timeline.add(entry("ONBOARDING_TASK", task.getId(),
                task.getCompletedAt() != null ? task.getCompletedAt().toLocalDate() : task.getDueDate(),
                task.getTaskName(), task.getStatus(), task.getDescription())));
        probation.forEach(record -> timeline.add(entry("PROBATION", record.getId(),
                record.getConfirmedOn() != null ? record.getConfirmedOn() : record.getStartDate(),
                "Probation " + record.getStatus(), record.getStatus(), record.getReviewerComments())));
        events.forEach(event -> timeline.add(entry("EVENT", event.getId(), event.getEffectiveDate(),
                event.getEventType(), event.getStatus(), event.getDescription())));
        revisions.forEach(revision -> timeline.add(entry("SALARY_REVISION",
                (Long) revision.get("id"), (LocalDate) revision.get("effectiveDate"),
                "Salary revision", (String) revision.get("status"), (String) revision.get("reason"))));
        timeline.sort(Comparator.comparing((Map<String, Object> e) -> (LocalDate) e.get("date"),
                Comparator.nullsLast(Comparator.reverseOrder())));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee", employeeSummary(employee));
        result.put("onboardingTasks", tasks);
        result.put("probationRecords", probation);
        result.put("events", events);
        result.put("salaryRevisions", revisions);
        result.put("timeline", timeline);
        return ApiResponse.ok(result);
    }

    private static Map<String, Object> employeeSummary(Employee employee) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", employee.getId());
        summary.put("employeeCode", employee.getEmployeeCode());
        summary.put("fullName", employee.getFullName());
        summary.put("departmentId", employee.getDepartmentId());
        summary.put("designationId", employee.getDesignationId());
        summary.put("reportingManagerId", employee.getReportingManagerId());
        summary.put("joiningDate", employee.getJoiningDate());
        summary.put("confirmationDate", employee.getConfirmationDate());
        summary.put("employmentStatus", employee.getEmploymentStatus());
        return summary;
    }

    private static Map<String, Object> entry(String type, Long id, LocalDate date,
                                             String title, String status, String description) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", type);
        entry.put("id", id);
        entry.put("date", date);
        entry.put("title", title);
        entry.put("status", status);
        entry.put("description", description);
        return entry;
    }
}
