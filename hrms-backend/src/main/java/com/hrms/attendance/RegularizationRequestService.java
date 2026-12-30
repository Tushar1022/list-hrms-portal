package com.hrms.attendance;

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
public class RegularizationRequestService extends CrudService<RegularizationRequest> {

    public static final String OWN = "ATTENDANCE.REGULARIZE.OWN";
    public static final String REPORTING_LINE = "ATTENDANCE.REGULARIZE.REPORTING_LINE";
    private static final String DOCUMENT_TYPE = "REGULARIZATION";
    private static final Set<String> FINAL_STATUSES = Set.of("APPROVED", "REJECTED", "RETURNED");

    private final RegularizationRequestRepository regularizationRequestRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AttendanceRecordService attendanceRecordService;
    private final ApprovalService approvalService;
    private final DataScopeHelper dataScopeHelper;
    private final NotificationService notificationService;
    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;

    public RegularizationRequestService(RegularizationRequestRepository regularizationRequestRepository,
                                        AttendanceRecordRepository attendanceRecordRepository,
                                        AttendanceRecordService attendanceRecordService,
                                        ApprovalService approvalService,
                                        DataScopeHelper dataScopeHelper,
                                        NotificationService notificationService,
                                        UserAccountRepository userAccountRepository,
                                        EmployeeRepository employeeRepository) {
        super(regularizationRequestRepository, RegularizationRequest.class, "RegularizationRequest");
        this.regularizationRequestRepository = regularizationRequestRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.attendanceRecordService = attendanceRecordService;
        this.approvalService = approvalService;
        this.dataScopeHelper = dataScopeHelper;
        this.notificationService = notificationService;
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
    }

    @Transactional
    public RegularizationRequest submit(Long employeeId, LocalDate attendanceDate,
                                        LocalDateTime checkIn, LocalDateTime checkOut, String reason) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long targetEmployeeId = employeeId != null ? employeeId : principal.getEmployeeId();
        if (targetEmployeeId == null) {
            throw new BusinessException("employeeId is required");
        }
        attendanceRecordService.verifyScope(OWN, targetEmployeeId);
        if (attendanceDate == null) {
            throw new BusinessException("attendanceDate is required");
        }
        if (attendanceDate.isAfter(LocalDate.now())) {
            throw new BusinessException("Attendance date cannot be in the future");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("Reason is required");
        }
        if (checkIn != null && checkOut != null && !checkOut.isAfter(checkIn)) {
            throw new BusinessException("Check-out must be after check-in");
        }
        boolean duplicate = regularizationRequestRepository
                .findByEmployeeIdAndAttendanceDateAndStatus(targetEmployeeId, attendanceDate, "PENDING")
                .isPresent();
        if (duplicate) {
            throw new BusinessException("A pending regularization request already exists for " + attendanceDate);
        }
        RegularizationRequest request = new RegularizationRequest();
        request.setEmployeeId(targetEmployeeId);
        request.setAttendanceDate(attendanceDate);
        request.setRequestedCheckIn(checkIn);
        request.setRequestedCheckOut(checkOut);
        request.setReason(reason.trim());
        request.setStatus("PENDING");
        RegularizationRequest saved = super.create(request);
        approvalService.initiate(DOCUMENT_TYPE, saved.getId(), principal.getId(),
                "Attendance regularization for " + attendanceDate);
        notifyEmployee(targetEmployeeId, "LEAVE", "Attendance regularization submitted",
                "Your regularization request for " + attendanceDate + " has been submitted.",
                "/attendance/regularization/" + saved.getId());
        notifyManager(targetEmployeeId, "Attendance regularization for " + attendanceDate,
                "Regularization request #" + saved.getId() + " is awaiting approval.",
                "/attendance/regularization/queue");
        return saved;
    }

    @Transactional
    public RegularizationRequest decide(Long id, String decision, String comments) {
        RegularizationRequest request = get(id);
        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending regularization requests can be decided");
        }
        String result = approvalService.decide(DOCUMENT_TYPE, id, decision, comments, REPORTING_LINE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        request.setApproverId(principal.getId());
        request.setApproverComments(comments);
        if (FINAL_STATUSES.contains(normalized)) {
            request.setStatus(normalized);
            request.setDecidedAt(LocalDateTime.now());
        }
        if ("APPROVED".equals(normalized)) {
            applyApprovedAttendance(request);
        }
        RegularizationRequest saved = regularizationRequestRepository.save(request);
        auditService.logStatus("DECIDE_" + normalized, entityType, id,
                "Regularization request #" + id + " decided as " + normalized);
        notifyEmployee(request.getEmployeeId(), "ATTENDANCE",
                "Attendance regularization " + normalized.toLowerCase(),
                "Your regularization request for " + request.getAttendanceDate() + " was " + normalized.toLowerCase()
                        + (comments == null || comments.isBlank() ? "" : ": " + comments),
                "/attendance/regularization/" + id);
        return saved;
    }

    @Transactional
    public RegularizationRequest cancel(Long id) {
        RegularizationRequest request = get(id);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean requester = request.getEmployeeId() != null
                && request.getEmployeeId().equals(principal.getEmployeeId());
        if (!requester && principal.getUsername() != null
                && principal.getUsername().equalsIgnoreCase(request.getCreatedBy())) {
            requester = true;
        }
        if (!requester) {
            throw new AccessDeniedException("Only the requester can cancel this regularization request");
        }
        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending regularization requests can be cancelled");
        }
        request.setStatus("CANCELLED");
        request.setDecidedAt(LocalDateTime.now());
        RegularizationRequest saved = regularizationRequestRepository.save(request);
        auditService.logStatus("CANCEL", entityType, id, "Cancelled regularization request #" + id);
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listView(String search, Map<String, String> filters,
                                                      Boolean activeOnly, String dateField,
                                                      LocalDate fromDate, LocalDate toDate,
                                                      int page, int size, String sortBy, String sortDir) {
        Specification<RegularizationRequest> spec = scopedSpec(search, filters, activeOnly,
                dateField, fromDate, toDate);
        Page<RegularizationRequest> result = regularizationRequestRepository.findAll(spec,
                PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                        Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                                sortBy != null && !sortBy.isBlank() ? sortBy : "id")));
        List<Map<String, Object>> views = result.getContent().stream()
                .map(AttendanceRecordService::toView).toList();
        return new PageResponse<>(views, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public RegularizationRequest getForCurrentUser(Long id) {
        RegularizationRequest request = get(id);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!Objects.equals(request.getEmployeeId(), principal.getEmployeeId())) {
            dataScopeHelper.verifyEmployeeAccess(REPORTING_LINE, request.getEmployeeId());
        }
        return request;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> queue() {
        List<ApprovalAction> pending = approvalService.pendingForCurrentUser(DOCUMENT_TYPE);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApprovalAction action : pending) {
            regularizationRequestRepository.findById(action.getDocumentId())
                    .filter(request -> "PENDING".equalsIgnoreCase(request.getStatus()))
                    .ifPresent(request -> {
                        Map<String, Object> view = AttendanceRecordService.toView(request);
                        view.put("approvalStage", action.getStageName());
                        view.put("approvalTitle", action.getTitle());
                        view.put("approvalStepOrder", action.getStepOrder());
                        result.add(view);
                    });
        }
        return result;
    }

    private void applyApprovedAttendance(RegularizationRequest request) {
        AttendanceRecord record = attendanceRecordRepository
                .findByEmployeeIdAndAttendanceDate(request.getEmployeeId(), request.getAttendanceDate())
                .orElseGet(() -> {
                    AttendanceRecord created = new AttendanceRecord();
                    created.setEmployeeId(request.getEmployeeId());
                    created.setAttendanceDate(request.getAttendanceDate());
                    created.setSource("MANUAL");
                    return created;
                });
        if (request.getRequestedCheckIn() != null) record.setCheckIn(request.getRequestedCheckIn());
        if (request.getRequestedCheckOut() != null) record.setCheckOut(request.getRequestedCheckOut());
        if (request.getRequestedStatus() != null && !request.getRequestedStatus().isBlank()) {
            record.setStatus(request.getRequestedStatus().toUpperCase(Locale.ROOT));
        } else if (record.getStatus() == null) {
            record.setStatus("PRESENT");
        }
        record.setRemarks("Regularized via request #" + request.getId());
        AttendanceRecordService.applyWorkMetrics(record, attendanceRecordService.activePolicy());
        attendanceRecordRepository.save(record);
        auditService.logStatus("REGULARIZE", "AttendanceRecord", record.getId(),
                "Updated attendance record for employee #" + request.getEmployeeId()
                        + " on " + request.getAttendanceDate());
    }

    private Specification<RegularizationRequest> scopedSpec(String search, Map<String, String> filters,
                                                            Boolean activeOnly, String dateField,
                                                            LocalDate fromDate, LocalDate toDate) {
        Specification<RegularizationRequest> spec = SpecificationBuilder.build(RegularizationRequest.class,
                search, filters, activeOnly, dateField, fromDate, toDate);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Set<Long> ownScope = dataScopeHelper.allowedEmployeeIds(OWN);
        Set<Long> teamScope = dataScopeHelper.allowedEmployeeIds(REPORTING_LINE);
        if (ownScope == null || teamScope == null) {
            return spec;
        }
        Set<Long> scoped = new HashSet<>(ownScope);
        if (teamScope != null) scoped.addAll(teamScope);
        if (principal.getEmployeeId() != null) scoped.add(principal.getEmployeeId());
        if (scoped.isEmpty()) {
            return spec.and((root, query, cb) -> cb.disjunction());
        }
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
