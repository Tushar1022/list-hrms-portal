package com.hrms.exitmanagement;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ExitManagementService {

    private final ExitRequestRepository exitRepository;
    private final ClearanceTaskRepository taskRepository;
    private final ExitInterviewRepository interviewRepository;
    private final FinalSettlementRepository settlementRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public ExitManagementService(ExitRequestRepository exitRepository,
                                 ClearanceTaskRepository taskRepository,
                                 ExitInterviewRepository interviewRepository,
                                 FinalSettlementRepository settlementRepository,
                                 EmployeeRepository employeeRepository,
                                 UserAccountRepository userAccountRepository,
                                 NotificationService notificationService,
                                 AuditService auditService,
                                 DataScopeHelper dataScopeHelper) {
        this.exitRepository = exitRepository;
        this.taskRepository = taskRepository;
        this.interviewRepository = interviewRepository;
        this.settlementRepository = settlementRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public ExitRequest initiate(ExitRequest request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        boolean own = principal.getEmployeeId() != null && principal.getEmployeeId().equals(employeeId);
        if (!own) dataScopeHelper.verifyEmployeeAccess("EXIT.INITIATE", employeeId);
        employeeRepository.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        ExitRequest entity = new ExitRequest();
        entity.setEmployeeId(employeeId);
        entity.setResignationDate(request.getResignationDate());
        entity.setLastWorkingDate(request.getLastWorkingDate());
        entity.setReason(request.getReason());
        entity.setStatus("SUBMITTED");
        ExitRequest saved = exitRepository.save(entity);
        auditService.logCurrent("CREATE", "EXIT_REQUEST", saved.getId(), "Exit request submitted");
        userAccountRepository.findByEmployeeId(employeeId).ifPresent(u ->
                notificationService.notify(u.getId(), "EXIT", "Exit request submitted",
                        "Your exit request #" + saved.getId() + " was submitted.", "/exit/requests"));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String status) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("EXIT.VIEW.DEPARTMENT");
        List<ExitRequest> list = status != null && !status.isBlank()
                ? exitRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(Locale.ROOT))
                : exitRepository.findAll();
        return list.stream()
                .filter(r -> allowed == null || allowed.contains(r.getEmployeeId()))
                .sorted(Comparator.comparing(ExitRequest::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::enrich).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(Long id) {
        ExitRequest request = exitRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", id));
        dataScopeHelper.verifyEmployeeAccess("EXIT.VIEW.DEPARTMENT", request.getEmployeeId());
        return enrich(request);
    }

    @Transactional
    public ExitRequest review(Long id, String decision, String comments) {
        ExitRequest request = exitRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", id));
        dataScopeHelper.verifyEmployeeAccess("EXIT.VIEW.DEPARTMENT", request.getEmployeeId());
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!principal.hasPermission("EXIT.APPROVE.DEPARTMENT")) {
            throw new org.springframework.security.access.AccessDeniedException("Missing EXIT.APPROVE.DEPARTMENT");
        }
        String normalized = decision == null ? "" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "UNDER_REVIEW", "CANCELLED").contains(normalized)) {
            throw new BusinessException("Invalid review decision");
        }
        request.setStatus(normalized);
        request.setManagerComments(comments);
        ExitRequest saved = exitRepository.save(request);
        auditService.logStatus("REVIEW_" + normalized, "EXIT_REQUEST", id, "Exit review: " + normalized);
        return saved;
    }

    @Transactional
    public ExitRequest confirm(Long id, String status, String hrComments) {
        ExitRequest request = exitRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", id));
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!principal.hasPermission("EXIT.MANAGE")) {
            throw new org.springframework.security.access.AccessDeniedException("Missing EXIT.MANAGE");
        }
        String normalized = status == null || status.isBlank() ? "CLEARED" : status.toUpperCase(Locale.ROOT);
        if (!Set.of("CLEARANCE_PENDING", "CLEARED", "COMPLETED", "CANCELLED", "APPROVED").contains(normalized)) {
            throw new BusinessException("Invalid status");
        }
        request.setStatus(normalized);
        request.setHrComments(hrComments);
        ExitRequest saved = exitRepository.save(request);
        auditService.logStatus("CONFIRM_" + normalized, "EXIT_REQUEST", id, "Exit status: " + normalized);
        userAccountRepository.findByEmployeeId(request.getEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "EXIT", "Exit status updated",
                        "Your exit request #" + id + " status is " + normalized, "/exit/requests"));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ClearanceTask> clearanceTasks(Long exitRequestId) {
        exitRepository.findById(exitRequestId).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", exitRequestId));
        return taskRepository.findByExitRequestIdOrderByIdAsc(exitRequestId);
    }

    @Transactional
    public List<ClearanceTask> createTasks(Long exitRequestId, List<ClearanceTask> tasks) {
        exitRepository.findById(exitRequestId).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", exitRequestId));
        if (tasks == null || tasks.isEmpty()) throw new BusinessException("tasks are required");
        List<ClearanceTask> saved = new ArrayList<>();
        for (ClearanceTask t : tasks) {
            if (t.getTaskName() == null || t.getTaskName().isBlank()) throw new BusinessException("taskName is required");
            t.setId(null);
            t.setExitRequestId(exitRequestId);
            t.setStatus(t.getStatus() == null ? "PENDING" : t.getStatus().toUpperCase(Locale.ROOT));
            saved.add(taskRepository.save(t));
        }
        auditService.logCurrent("CREATE", "CLEARANCE_TASK", exitRequestId, "Created " + saved.size() + " clearance tasks");
        return saved;
    }

    @Transactional
    public ClearanceTask clearTask(Long taskId, String decision, String remarks) {
        ClearanceTask task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("ClearanceTask", taskId));
        String normalized = decision == null ? "CLEARED" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("CLEARED", "WAIVED", "IN_PROGRESS", "PENDING").contains(normalized)) {
            throw new BusinessException("Invalid clearance decision");
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        task.setStatus(normalized);
        task.setRemarks(remarks);
        if ("CLEARED".equals(normalized) || "WAIVED".equals(normalized)) {
            task.setClearedBy(principal.getId());
            task.setClearedAt(LocalDateTime.now());
        }
        ClearanceTask saved = taskRepository.save(task);
        auditService.logStatus("CLEARANCE_" + normalized, "CLEARANCE_TASK", taskId, "Clearance task " + normalized.toLowerCase());
        return saved;
    }

    @Transactional
    public ExitInterview recordInterview(ExitInterview request) {
        exitRepository.findById(request.getExitRequestId()).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", request.getExitRequestId()));
        request.setId(null);
        ExitInterview saved = interviewRepository.save(request);
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "EXIT_INTERVIEW", saved.getId(),
                "feedback,reasonCategory,confidentialNotes", "Exit interview recorded");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ExitInterview> interviews(Long exitRequestId) {
        if (exitRequestId != null) return interviewRepository.findByExitRequestId(exitRequestId);
        return interviewRepository.findAll();
    }

    @Transactional
    public FinalSettlementInput saveSettlement(FinalSettlementInput request) {
        exitRepository.findById(request.getExitRequestId()).orElseThrow(() -> new ResourceNotFoundException("ExitRequest", request.getExitRequestId()));
        FinalSettlementInput entity = request.getId() == null ? new FinalSettlementInput()
                : settlementRepository.findById(request.getId()).orElseThrow(() -> new ResourceNotFoundException("FinalSettlementInput", request.getId()));
        if (request.getPendingLeaveEncashment() != null) entity.setPendingLeaveEncashment(request.getPendingLeaveEncashment());
        if (request.getBonusAmount() != null) entity.setBonusAmount(request.getBonusAmount());
        if (request.getDeductions() != null) entity.setDeductions(request.getDeductions());
        if (request.getStatus() != null && !request.getStatus().isBlank()) entity.setStatus(request.getStatus().toUpperCase(Locale.ROOT));
        if (request.getRemarks() != null) entity.setRemarks(request.getRemarks());
        entity.setExitRequestId(request.getExitRequestId());
        BigDecimal leave = nvl(entity.getPendingLeaveEncashment());
        BigDecimal bonus = nvl(entity.getBonusAmount());
        BigDecimal deductions = nvl(entity.getDeductions());
        entity.setNetAmount(leave.add(bonus).subtract(deductions));
        if (entity.getStatus() == null || entity.getStatus().isBlank()) entity.setStatus("DRAFT");
        FinalSettlementInput saved = settlementRepository.save(entity);
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "FINAL_SETTLEMENT", saved.getId(),
                "pendingLeaveEncashment,bonusAmount,deductions,netAmount", "Settlement saved: " + saved.getStatus());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<FinalSettlementInput> settlements(Long exitRequestId) {
        if (exitRequestId != null) return settlementRepository.findByExitRequestId(exitRequestId);
        return settlementRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report() {
        Map<String, Object> out = new LinkedHashMap<>();
        List<ExitRequest> all = exitRepository.findAll();
        out.put("totalExits", all.size());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ExitRequest r : all) byStatus.merge(r.getStatus(), 1L, Long::sum);
        out.put("byStatus", byStatus);
        out.put("totalClearanceTasks", taskRepository.count());
        out.put("clearedTasks", taskRepository.findAll().stream().filter(t -> "CLEARED".equalsIgnoreCase(t.getStatus())).count());
        out.put("pendingTasks", taskRepository.findAll().stream().filter(t -> "PENDING".equalsIgnoreCase(t.getStatus()) || "IN_PROGRESS".equalsIgnoreCase(t.getStatus())).count());
        out.put("interviews", interviewRepository.count());
        out.put("settlements", settlementRepository.count());
        out.put("totalNetSettlement", settlementRepository.findAll().stream()
                .map(s -> nvl(s.getNetAmount())).reduce(BigDecimal.ZERO, BigDecimal::add));
        List<Map<String, Object>> rows = all.stream().map(this::enrich).toList();
        out.put("requests", rows);
        return out;
    }

    private BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private Map<String, Object> enrich(ExitRequest r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("employeeId", r.getEmployeeId());
        employeeRepository.findById(r.getEmployeeId()).ifPresent(e -> {
            map.put("employeeName", e.getFullName());
            map.put("employeeCode", e.getEmployeeCode());
            map.put("departmentId", e.getDepartmentId());
        });
        map.put("resignationDate", r.getResignationDate());
        map.put("lastWorkingDate", r.getLastWorkingDate());
        map.put("reason", r.getReason());
        map.put("status", r.getStatus());
        map.put("managerComments", r.getManagerComments());
        map.put("hrComments", r.getHrComments());
        map.put("createdAt", r.getCreatedAt());
        return map;
    }

    @Getter
    @Setter
    public static class ReviewRequest {
        private String decision;
        private String comments;
    }
}
