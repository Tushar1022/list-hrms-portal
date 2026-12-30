package com.hrms.schedule;

import com.hrms.approval.ApprovalAction;
import com.hrms.approval.ApprovalService;
import com.hrms.common.*;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ShiftChangeRequestService extends CrudService<ShiftChangeRequest> {

    public static final String OWN = "SCHEDULE.REQUEST.OWN";
    public static final String APPROVE = "SCHEDULE.APPROVE.REPORTING_LINE";
    public static final String VIEW_TEAM = "SCHEDULE.VIEW.TEAM";
    private static final String DOCUMENT_TYPE = "SHIFT_CHANGE";

    private final ShiftChangeRequestRepository shiftChangeRequestRepository;
    private final ShiftRepository shiftRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftAssignmentService shiftAssignmentService;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalService approvalService;
    private final NotificationService notificationService;
    private final DataScopeHelper dataScopeHelper;

    public ShiftChangeRequestService(ShiftChangeRequestRepository shiftChangeRequestRepository,
                                    ShiftRepository shiftRepository,
                                    ShiftAssignmentRepository shiftAssignmentRepository,
                                    ShiftAssignmentService shiftAssignmentService,
                                    EmployeeRepository employeeRepository,
                                    UserAccountRepository userAccountRepository,
                                    ApprovalService approvalService,
                                    NotificationService notificationService,
                                    DataScopeHelper dataScopeHelper) {
        super(shiftChangeRequestRepository, ShiftChangeRequest.class, "ShiftChangeRequest");
        this.shiftChangeRequestRepository = shiftChangeRequestRepository;
        this.shiftRepository = shiftRepository;
        this.shiftAssignmentRepository = shiftAssignmentRepository;
        this.shiftAssignmentService = shiftAssignmentService;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalService = approvalService;
        this.notificationService = notificationService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public ShiftChangeRequest submit(Long employeeId, Long fromShiftId, Long toShiftId,
                                     LocalDate effectiveDate, String reason) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long targetEmployeeId = employeeId != null ? employeeId : principal.getEmployeeId();
        if (targetEmployeeId == null) {
            throw new BusinessException("employeeId is required");
        }
        verifyOwnOrScope(targetEmployeeId);
        if (effectiveDate == null) {
            throw new BusinessException("effectiveDate is required");
        }
        if (toShiftId == null || !shiftRepository.existsById(toShiftId)) {
            throw new BusinessException("Valid toShiftId is required");
        }
        if (fromShiftId != null && !shiftRepository.existsById(fromShiftId)) {
            throw new BusinessException("Invalid fromShiftId");
        }
        boolean duplicate = shiftChangeRequestRepository.findByEmployeeIdAndStatus(targetEmployeeId, "PENDING")
                .stream().anyMatch(request -> effectiveDate.equals(request.getEffectiveDate()));
        if (duplicate) {
            throw new BusinessException("A pending shift change request already exists for " + effectiveDate);
        }
        Long resolvedFromShiftId = fromShiftId != null ? fromShiftId
                : shiftAssignmentRepository.findFirstByEmployeeIdAndStatusOrderByEffectiveDateDescIdDesc(
                        targetEmployeeId, "ACTIVE").map(ShiftAssignment::getShiftId).orElse(null);
        ShiftChangeRequest request = new ShiftChangeRequest();
        request.setEmployeeId(targetEmployeeId);
        request.setFromShiftId(resolvedFromShiftId);
        request.setToShiftId(toShiftId);
        request.setEffectiveDate(effectiveDate);
        request.setReason(reason);
        request.setStatus("PENDING");
        ShiftChangeRequest saved = super.create(request);
        approvalService.initiate(DOCUMENT_TYPE, saved.getId(), principal.getId(),
                "Shift change request effective " + effectiveDate);
        notifyEmployee(targetEmployeeId, "SHIFT_CHANGE", "Shift change request submitted",
                "Your shift change request effective " + effectiveDate + " has been submitted.",
                "/schedule/change-requests/" + saved.getId());
        notifyManager(targetEmployeeId, "Shift change approval required",
                "Shift change request #" + saved.getId() + " is awaiting your approval.",
                "/schedule/change-requests/queue");
        return saved;
    }

    @Transactional
    public ShiftChangeRequest decide(Long id, String decision, String comments) {
        ShiftChangeRequest request = get(id);
        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending shift change requests can be decided");
        }
        String result = approvalService.decide(DOCUMENT_TYPE, id, decision, comments, APPROVE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        request.setApproverId(principal.getId());
        request.setApproverComments(comments);
        if (Set.of("APPROVED", "REJECTED", "RETURNED").contains(normalized)) {
            request.setStatus(normalized);
            request.setDecidedAt(LocalDateTime.now());
        }
        if ("APPROVED".equals(normalized)) {
            applyApprovedShift(request, principal.getId());
        }
        ShiftChangeRequest saved = shiftChangeRequestRepository.save(request);
        auditService.logStatus("DECIDE_" + normalized, entityType, id,
                "Shift change request #" + id + " decided as " + normalized);
        notifyEmployee(request.getEmployeeId(), "SHIFT_CHANGE",
                "Shift change request " + normalized.toLowerCase(),
                "Your shift change request effective " + request.getEffectiveDate()
                        + " was " + normalized.toLowerCase()
                        + (comments == null || comments.isBlank() ? "" : ": " + comments),
                "/schedule/change-requests/" + id);
        return saved;
    }

    @Transactional
    public ShiftChangeRequest cancel(Long id) {
        ShiftChangeRequest request = get(id);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean requester = request.getEmployeeId() != null
                && request.getEmployeeId().equals(principal.getEmployeeId());
        if (!requester && principal.getUsername() != null
                && principal.getUsername().equalsIgnoreCase(request.getCreatedBy())) {
            requester = true;
        }
        if (!requester) {
            throw new AccessDeniedException("Only the requester can cancel this shift change request");
        }
        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending shift change requests can be cancelled");
        }
        request.setStatus("CANCELLED");
        request.setDecidedAt(LocalDateTime.now());
        ShiftChangeRequest saved = shiftChangeRequestRepository.save(request);
        auditService.logStatus("CANCEL", entityType, id, "Cancelled shift change request #" + id);
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listScoped(String search, Map<String, String> filters,
                                                        Boolean activeOnly, String dateField,
                                                        LocalDate fromDate, LocalDate toDate,
                                                        int page, int size, String sortBy, String sortDir) {
        Specification<ShiftChangeRequest> spec = scopedSpec(search, filters, activeOnly, dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "effectiveDate"));
        Page<ShiftChangeRequest> result = shiftChangeRequestRepository.findAll(spec, pageable);
        return new PageResponse<>(result.getContent().stream().map(ScheduleViews::toView).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> queue() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApprovalAction action : approvalService.pendingForCurrentUser(DOCUMENT_TYPE)) {
            shiftChangeRequestRepository.findById(action.getDocumentId())
                    .filter(request -> "PENDING".equalsIgnoreCase(request.getStatus()))
                    .ifPresent(request -> {
                        Map<String, Object> view = ScheduleViews.toView(request);
                        view.put("approvalStage", action.getStageName());
                        view.put("approvalTitle", action.getTitle());
                        view.put("approvalStepOrder", action.getStepOrder());
                        result.add(view);
                    });
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ShiftChangeRequest getForCurrentUser(Long id) {
        ShiftChangeRequest request = get(id);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!Objects.equals(request.getEmployeeId(), principal.getEmployeeId())) {
            dataScopeHelper.verifyEmployeeAccess(VIEW_TEAM, request.getEmployeeId());
        }
        return request;
    }

    public void verifyOwnOrScope(Long employeeId) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) return;
        dataScopeHelper.verifyEmployeeAccess(OWN, employeeId);
    }

    private void applyApprovedShift(ShiftChangeRequest request, Long approverUserId) {
        List<ShiftAssignment> activeAssignments = shiftAssignmentRepository
                .findByEmployeeIdAndStatus(request.getEmployeeId(), "ACTIVE");
        for (ShiftAssignment active : activeAssignments) {
            if (!active.getShiftId().equals(request.getToShiftId())
                    && !active.getEffectiveDate().isAfter(request.getEffectiveDate())) {
                active.setStatus("ENDED");
                LocalDate endDate = request.getEffectiveDate().minusDays(1);
                if (!endDate.isBefore(active.getEffectiveDate())) {
                    active.setEndDate(endDate);
                }
                shiftAssignmentRepository.save(active);
                auditService.logStatus("END", "ShiftAssignment", active.getId(),
                        "Ended active shift assignment due to approved shift change request #" + request.getId());
            }
        }
        boolean duplicateAssignment = shiftAssignmentRepository
                .findByEmployeeIdAndStatus(request.getEmployeeId(), "ACTIVE").stream()
                .anyMatch(assignment -> assignment.getShiftId().equals(request.getToShiftId())
                        && assignment.getEffectiveDate().equals(request.getEffectiveDate()));
        if (!duplicateAssignment) {
            ShiftAssignment assignment = new ShiftAssignment();
            assignment.setEmployeeId(request.getEmployeeId());
            assignment.setShiftId(request.getToShiftId());
            assignment.setEffectiveDate(request.getEffectiveDate());
            assignment.setStatus("ACTIVE");
            assignment.setAssignedBy(approverUserId);
            assignment.setRemarks("Approved shift change request #" + request.getId());
            shiftAssignmentService.create(assignment);
        }
    }

    private Specification<ShiftChangeRequest> scopedSpec(String search, Map<String, String> filters,
                                                        Boolean activeOnly, String dateField,
                                                        LocalDate fromDate, LocalDate toDate) {
        Specification<ShiftChangeRequest> spec = SpecificationBuilder.build(ShiftChangeRequest.class,
                search, filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> ownScope = dataScopeHelper.allowedEmployeeIds(OWN);
        Set<Long> teamScope = dataScopeHelper.allowedEmployeeIds(VIEW_TEAM);
        if (ownScope == null || teamScope == null) return spec;
        Set<Long> scoped = new HashSet<>(ownScope);
        if (teamScope != null) scoped.addAll(teamScope);
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        if (ownId != null) scoped.add(ownId);
        if (scoped.isEmpty()) return spec.and((root, query, cb) -> cb.disjunction());
        Set<Long> finalScope = scoped;
        return spec.and((root, query, cb) -> root.get("employeeId").in(finalScope));
    }

    private void notifyEmployee(Long employeeId, String category, String title, String message, String link) {
        userAccountRepository.findByEmployeeId(employeeId)
                .ifPresent(account -> notificationService.notify(account.getId(), category, title, message, link));
    }

    private void notifyManager(Long employeeId, String title, String message, String link) {
        employeeRepository.findById(employeeId)
                .map(Employee::getReportingManagerId)
                .flatMap(userAccountRepository::findByEmployeeId)
                .ifPresent(account -> notificationService.notify(account.getId(), "APPROVAL", title, message, link));
    }
}
