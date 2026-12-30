package com.hrms.leave;

import com.hrms.approval.ApprovalAction;
import com.hrms.approval.ApprovalService;
import com.hrms.audit.AuditService;
import com.hrms.common.*;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.organization.Holiday;
import com.hrms.organization.HolidayRepository;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LeaveRequestService {

    public static final String VIEW_OWN = "LEAVE.VIEW.OWN";
    public static final String APPLY = "LEAVE.APPLY";
    public static final String APPROVE = "LEAVE.APPROVE.REPORTING_LINE";
    public static final String VIEW_DEPARTMENT = "LEAVE.VIEW.DEPARTMENT";
    public static final String REPORT_VIEW = "LEAVE.REPORT.VIEW";
    private static final String DOCUMENT_TYPE = "LEAVE";
    private static final BigDecimal HALF_DAY = new BigDecimal("0.50");
    private static final Set<String> ACTIVE_STATUSES = Set.of("PENDING", "APPROVED");
    private static final Set<String> FINAL_STATUSES = Set.of("APPROVED", "REJECTED", "RETURNED");

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final AuditService auditService;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveLedgerRepository leaveLedgerRepository;
    private final HolidayRepository holidayRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalService approvalService;
    private final NotificationService notificationService;
    private final DataScopeHelper dataScopeHelper;

    public LeaveRequestService(LeaveRequestRepository leaveRequestRepository,
                               LeaveBalanceRepository leaveBalanceRepository,
                               LeaveBalanceService leaveBalanceService,
                               AuditService auditService,
                               LeaveTypeRepository leaveTypeRepository,
                               LeavePolicyRepository leavePolicyRepository,
                               LeaveLedgerRepository leaveLedgerRepository,
                               HolidayRepository holidayRepository,
                               EmployeeRepository employeeRepository,
                               UserAccountRepository userAccountRepository,
                               ApprovalService approvalService,
                               NotificationService notificationService,
                               DataScopeHelper dataScopeHelper) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.auditService = auditService;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.leaveLedgerRepository = leaveLedgerRepository;
        this.holidayRepository = holidayRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalService = approvalService;
        this.notificationService = notificationService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public LeaveRequest apply(ApplyRequest request) {
        if (request == null) throw new BusinessException("Leave request details are required");
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        verifyOwnOrScope(employeeId);
        LeaveType leaveType = leaveTypeRepository.findById(request.getLeaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("LeaveType", request.getLeaveTypeId()));
        LocalDate startDate = request.getStartDate();
        LocalDate endDate = request.getEndDate();
        if (startDate == null || endDate == null) {
            throw new BusinessException("startDate and endDate are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new BusinessException("startDate cannot be after endDate");
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        validateGenderRestriction(leaveType, employee);
        LeavePolicy policy = resolvePolicy(leaveType.getId(), employee.getEmploymentType());
        validatePolicyConstraints(policy, employee, startDate, endDate);

        List<LeaveRequest> overlaps = leaveRequestRepository
                .findByEmployeeIdAndStartDateLessThanEqualAndEndDateGreaterThanEqualAndStatusIn(
                        employeeId, endDate, startDate, ACTIVE_STATUSES);
        if (!overlaps.isEmpty()) {
            throw new BusinessException("Leave request overlaps with an existing pending or approved request");
        }

        Set<LocalDate> holidays = Boolean.TRUE.equals(request.getExcludeHolidays())
                ? holidaysBetween(startDate, endDate) : Set.of();
        int workingDays = countWorkingDays(startDate, endDate, holidays);
        if (workingDays == 0) {
            throw new BusinessException("Leave request contains no working days");
        }
        boolean halfDay = request.isHalfDay();
        if (halfDay && (workingDays > 1 || (policy != null && !policy.isAllowHalfDay()))) {
            throw new BusinessException("Half-day leave is allowed only for a single day and when permitted by policy");
        }
        BigDecimal days = halfDay ? HALF_DAY : BigDecimal.valueOf(workingDays);
        if (policy != null && policy.getMaxConsecutiveDays() > 0
                && days.compareTo(BigDecimal.valueOf(policy.getMaxConsecutiveDays())) > 0) {
            throw new BusinessException("Leave exceeds maximum consecutive days allowed by policy");
        }

        LeaveBalance balance = leaveBalanceService.getOrCreateBalance(employeeId, leaveType.getId(), startDate.getYear());
        BigDecimal available = leaveBalanceService.available(balance);
        if ((policy == null || !policy.isAllowNegativeBalance())
                && days.compareTo(available) > 0) {
            throw new BusinessException("Insufficient leave balance. Available: " + available + ", requested: " + days);
        }
        balance.setPending(LeaveBalanceService.normalize(balance.getPending().add(days)));
        leaveBalanceRepository.save(balance);

        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setEmployeeId(employeeId);
        leaveRequest.setLeaveTypeId(leaveType.getId());
        leaveRequest.setStartDate(startDate);
        leaveRequest.setEndDate(endDate);
        leaveRequest.setDays(days);
        leaveRequest.setHalfDay(halfDay);
        leaveRequest.setHalfDaySession(halfDay
                ? (request.getHalfDaySession() == null || request.getHalfDaySession().isBlank()
                    ? "FIRST_HALF" : request.getHalfDaySession().toUpperCase(Locale.ROOT))
                : null);
        leaveRequest.setReason(request.getReason());
        leaveRequest.setStatus("PENDING");
        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        auditService.logCurrent("CREATE", "LEAVE_REQUEST", saved.getId(),
                "Submitted leave request for employee #" + employeeId + " from " + startDate + " to " + endDate);
        approvalService.initiate(DOCUMENT_TYPE, saved.getId(), principal.getId(),
                "Leave request for " + startDate + " to " + endDate + " (" + days + " days)");
        notifyEmployee(employeeId, "LEAVE", "Leave request submitted",
                "Your leave request for " + startDate + " to " + endDate + " has been submitted.",
                "/leave/requests/" + saved.getId());
        notifyManager(employeeId, "Leave approval required",
                "Leave request #" + saved.getId() + " for employee #" + employeeId
                        + " is awaiting your approval.",
                "/leave/approval-queue");
        return saved;
    }

    @Transactional
    public LeaveRequest decide(Long id, String decision, String comments) {
        LeaveRequest request = get(id);
        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending leave requests can be decided");
        }
        String result = approvalService.decide(DOCUMENT_TYPE, id, decision, comments, APPROVE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        LeaveBalance balance = leaveBalanceService.getOrCreateBalance(
                request.getEmployeeId(), request.getLeaveTypeId(), request.getStartDate().getYear());
        if ("APPROVED".equals(normalized)) {
            balance.setPending(LeaveBalanceService.normalize(
                    balance.getPending().subtract(request.getDays()).max(BigDecimal.ZERO)));
            balance.setUsed(LeaveBalanceService.normalize(balance.getUsed().add(request.getDays())));
            leaveBalanceRepository.save(balance);
            recordLedger(request.getEmployeeId(), request.getLeaveTypeId(),
                    request.getStartDate().getYear(), LocalDate.now(), "LEAVE_APPLIED",
                    request.getDays(), request.getId(),
                    "Leave approved from " + request.getStartDate() + " to " + request.getEndDate());
        } else if ("REJECTED".equals(normalized) || "RETURNED".equals(normalized)) {
            balance.setPending(LeaveBalanceService.normalize(
                    balance.getPending().subtract(request.getDays()).max(BigDecimal.ZERO)));
            leaveBalanceRepository.save(balance);
            recordLedger(request.getEmployeeId(), request.getLeaveTypeId(),
                    request.getStartDate().getYear(), LocalDate.now(), "LEAVE_CANCELLED",
                    request.getDays().negate(), request.getId(),
                    "Pending leave reversed on " + normalized.toLowerCase());
        }
        if (FINAL_STATUSES.contains(normalized)) {
            request.setStatus(normalized);
            request.setApproverId(principal.getId());
            request.setApproverComments(comments);
            request.setDecidedAt(LocalDateTime.now());
        } else {
            request.setApproverComments(comments);
        }
        LeaveRequest saved = leaveRequestRepository.save(request);
        auditService.logStatus("DECIDE_" + normalized, "LEAVE_REQUEST", id,
                "Leave request #" + id + " decision: " + normalized);
        if (FINAL_STATUSES.contains(normalized)) {
            notifyEmployee(request.getEmployeeId(), "LEAVE",
                    "Leave request " + normalized.toLowerCase(),
                    "Your leave request for " + request.getStartDate() + " to " + request.getEndDate()
                            + " was " + normalized.toLowerCase()
                            + (comments == null || comments.isBlank() ? "" : ": " + comments),
                    "/leave/requests/" + id);
        }
        return saved;
    }

    @Transactional
    public LeaveRequest cancel(Long id) {
        LeaveRequest request = get(id);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean requester = request.getEmployeeId() != null
                && request.getEmployeeId().equals(principal.getEmployeeId());
        if (!requester && principal.getUsername() != null
                && principal.getUsername().equalsIgnoreCase(request.getCreatedBy())) {
            requester = true;
        }
        if (!requester) {
            throw new AccessDeniedException("Only the requester can cancel this leave request");
        }
        if (!"PENDING".equalsIgnoreCase(request.getStatus())
                && !"APPROVED".equalsIgnoreCase(request.getStatus())) {
            throw new BusinessException("Only pending or approved leave requests can be cancelled");
        }
        LeaveBalance balance = leaveBalanceService.getOrCreateBalance(
                request.getEmployeeId(), request.getLeaveTypeId(), request.getStartDate().getYear());
        if ("PENDING".equalsIgnoreCase(request.getStatus())) {
            balance.setPending(LeaveBalanceService.normalize(
                    balance.getPending().subtract(request.getDays()).max(BigDecimal.ZERO)));
        } else {
            balance.setUsed(LeaveBalanceService.normalize(
                    balance.getUsed().subtract(request.getDays()).max(BigDecimal.ZERO)));
        }
        leaveBalanceRepository.save(balance);
        recordLedger(request.getEmployeeId(), request.getLeaveTypeId(),
                request.getStartDate().getYear(), LocalDate.now(), "LEAVE_CANCELLED",
                request.getDays().negate(), request.getId(), "Leave request cancelled");
        request.setStatus("CANCELLED");
        request.setDecidedAt(LocalDateTime.now());
        LeaveRequest saved = leaveRequestRepository.save(request);
        auditService.logStatus("CANCEL", "LEAVE_REQUEST", id, "Cancelled leave request #" + id);
        notifyEmployee(request.getEmployeeId(), "LEAVE", "Leave request cancelled",
                "Your leave request for " + request.getStartDate() + " to " + request.getEndDate()
                        + " has been cancelled.",
                "/leave/requests/" + id);
        return saved;
    }

    @Transactional(readOnly = true)
    public LeaveRequest get(Long id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LeaveRequest", id));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getBalance(Long employeeId, int year) {
        Long targetEmployeeId = employeeId != null ? employeeId : UserDetailsServiceImpl.current().getEmployeeId();
        if (targetEmployeeId == null) throw new BusinessException("employeeId is required");
        verifyOwnOrScope(targetEmployeeId);
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, type -> type));
        List<Map<String, Object>> result = new ArrayList<>();
        for (LeaveType type : types.values().stream()
                .filter(LeaveType::isActive)
                .sorted(Comparator.comparing(LeaveType::getCode))
                .toList()) {
            LeaveBalance balance = leaveBalanceService.getOrCreateBalance(targetEmployeeId, type.getId(), year);
            Map<String, Object> view = toView(balance);
            view.put("leaveTypeCode", type.getCode());
            view.put("leaveTypeName", type.getName());
            view.put("available", leaveBalanceService.available(balance));
            result.add(view);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listRequests(String search, Map<String, String> filters,
                                                          Boolean activeOnly, String dateField,
                                                          LocalDate fromDate, LocalDate toDate,
                                                          int page, int size, String sortBy, String sortDir) {
        Specification<LeaveRequest> spec = scopedSpec(VIEW_OWN, search, filters, activeOnly,
                dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "startDate"));
        Page<LeaveRequest> result = leaveRequestRepository.findAll(spec, pageable);
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, type -> type));
        List<Map<String, Object>> views = result.getContent().stream()
                .map(request -> enrichRequest(request, types.get(request.getLeaveTypeId())))
                .toList();
        return new PageResponse<>(views, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> approvalQueue() {
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, type -> type));
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApprovalAction action : approvalService.pendingForCurrentUser(DOCUMENT_TYPE)) {
            leaveRequestRepository.findById(action.getDocumentId())
                    .filter(request -> "PENDING".equalsIgnoreCase(request.getStatus()))
                    .ifPresent(request -> {
                        Map<String, Object> view = enrichRequest(request, types.get(request.getLeaveTypeId()));
                        view.put("approvalStage", action.getStageName());
                        view.put("approvalTitle", action.getTitle());
                        view.put("approvalStepOrder", action.getStepOrder());
                        result.add(view);
                    });
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> teamCalendar(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null ? to : start.plusMonths(1).minusDays(1);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(VIEW_DEPARTMENT);
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, type -> type));
        return leaveRequestRepository
                .findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(ACTIVE_STATUSES, end, start)
                .stream()
                .filter(request -> allowed == null || allowed.contains(request.getEmployeeId()))
                .sorted(Comparator.comparing(LeaveRequest::getStartDate))
                .map(request -> enrichRequest(request, types.get(request.getLeaveTypeId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> reports(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null ? to : LocalDate.now();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(REPORT_VIEW);
        List<LeaveRequest> requests = leaveRequestRepository
                .findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(ALL_STATUSES(), end, start)
                .stream()
                .filter(request -> allowed == null || allowed.contains(request.getEmployeeId()))
                .toList();
        Map<Long, Map<String, Object>> grouped = new TreeMap<>();
        for (LeaveRequest request : requests) {
            Map<String, Object> row = grouped.computeIfAbsent(request.getEmployeeId(), id -> {
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("employeeId", id);
                summary.put("totalRequests", 0);
                summary.put("totalDays", BigDecimal.ZERO);
                summary.put("approvedDays", BigDecimal.ZERO);
                summary.put("pendingDays", BigDecimal.ZERO);
                summary.put("cancelledDays", BigDecimal.ZERO);
                summary.put("byType", new LinkedHashMap<String, BigDecimal>());
                return summary;
            });
            row.put("totalRequests", (Integer) row.get("totalRequests") + 1);
            BigDecimal days = request.getDays() == null ? BigDecimal.ZERO : request.getDays();
            row.put("totalDays", ((BigDecimal) row.get("totalDays")).add(days));
            String status = request.getStatus() == null ? "" : request.getStatus().toUpperCase(Locale.ROOT);
            if ("APPROVED".equals(status)) {
                row.put("approvedDays", ((BigDecimal) row.get("approvedDays")).add(days));
            } else if ("PENDING".equals(status)) {
                row.put("pendingDays", ((BigDecimal) row.get("pendingDays")).add(days));
            } else if ("CANCELLED".equals(status) || "REJECTED".equals(status) || "RETURNED".equals(status)) {
                row.put("cancelledDays", ((BigDecimal) row.get("cancelledDays")).add(days));
            }
            @SuppressWarnings("unchecked")
            Map<String, BigDecimal> byType = (Map<String, BigDecimal>) row.get("byType");
            byType.merge(String.valueOf(request.getLeaveTypeId()), days, BigDecimal::add);
        }
        return new ArrayList<>(grouped.values());
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportCsv(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null ? to : LocalDate.now();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(REPORT_VIEW);
        Map<Long, LeaveType> types = leaveTypeRepository.findAll().stream()
                .collect(Collectors.toMap(LeaveType::getId, type -> type));
        List<Map<String, Object>> rows = leaveRequestRepository
                .findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(ALL_STATUSES(), end, start)
                .stream()
                .filter(request -> allowed == null || allowed.contains(request.getEmployeeId()))
                .sorted(Comparator.comparing(LeaveRequest::getStartDate))
                .map(request -> enrichRequest(request, types.get(request.getLeaveTypeId())))
                .toList();
        return CsvExporter.csv("leave-report.csv", rows,
                column("Employee ID", "employeeId"),
                column("Leave Type", "leaveTypeName"),
                column("Start Date", "startDate"),
                column("End Date", "endDate"),
                column("Days", "days"),
                column("Half Day", "halfDay"),
                column("Half Day Session", "halfDaySession"),
                column("Status", "status"),
                column("Reason", "reason"));
    }

    public void verifyOwnOrScope(Long employeeId) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) {
            return;
        }
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, employeeId);
    }

    private void recordLedger(Long employeeId, Long leaveTypeId, int year, LocalDate transactionDate,
                              String transactionType, BigDecimal days, Long referenceId, String remarks) {
        LeaveLedger ledger = new LeaveLedger();
        ledger.setEmployeeId(employeeId);
        ledger.setLeaveTypeId(leaveTypeId);
        ledger.setYear(year);
        ledger.setTransactionDate(transactionDate);
        ledger.setTransactionType(transactionType);
        ledger.setDays(days.setScale(2, RoundingMode.HALF_UP));
        ledger.setReferenceId(referenceId);
        ledger.setRemarks(remarks);
        leaveLedgerRepository.save(ledger);
    }

    private Set<LocalDate> holidaysBetween(LocalDate start, LocalDate end) {
        List<Holiday> holidays = holidayRepository.findAll((root, query, cb) ->
                cb.between(root.get("holidayDate"), start, end));
        return holidays.stream().map(Holiday::getHolidayDate).collect(Collectors.toSet());
    }

    private static int countWorkingDays(LocalDate start, LocalDate end, Set<LocalDate> holidays) {
        int count = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            DayOfWeek day = date.getDayOfWeek();
            if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) continue;
            if (holidays.contains(date)) continue;
            count++;
        }
        return count;
    }

    private LeavePolicy resolvePolicy(Long leaveTypeId, String employmentType) {
        List<LeavePolicy> policies = leavePolicyRepository.findByLeaveTypeId(leaveTypeId).stream()
                .filter(LeavePolicy::isActive)
                .toList();
        return policies.stream()
                .filter(policy -> employmentType != null
                        && employmentType.equalsIgnoreCase(policy.getEmploymentType()))
                .findFirst()
                .or(() -> policies.stream().filter(policy -> policy.getEmploymentType() == null
                        || policy.getEmploymentType().isBlank()).findFirst())
                .orElse(null);
    }

    private static void validateGenderRestriction(LeaveType leaveType, Employee employee) {
        String restriction = leaveType.getGenderRestriction();
        if (restriction == null || restriction.isBlank() || "ANY".equalsIgnoreCase(restriction)) return;
        if (employee.getGender() == null || !restriction.equalsIgnoreCase(employee.getGender())) {
            throw new BusinessException("Leave type " + leaveType.getCode()
                    + " is restricted to " + restriction + " employees");
        }
    }

    private static void validatePolicyConstraints(LeavePolicy policy, Employee employee,
                                                  LocalDate startDate, LocalDate endDate) {
        if (policy == null) return;
        if (policy.getMinServiceMonths() > 0 && employee.getJoiningDate() != null) {
            long months = ChronoUnit.MONTHS.between(employee.getJoiningDate(), startDate);
            if (months < policy.getMinServiceMonths()) {
                throw new BusinessException("Minimum service of " + policy.getMinServiceMonths()
                        + " months is required for this leave type");
            }
        }
        if (policy.getAdvanceNoticeDays() > 0) {
            long noticeDays = ChronoUnit.DAYS.between(LocalDate.now(), startDate);
            if (noticeDays < policy.getAdvanceNoticeDays()) {
                throw new BusinessException("Leave requires " + policy.getAdvanceNoticeDays()
                        + " days advance notice");
            }
        }
        if (policy.getMaxConsecutiveDays() > 0
                && ChronoUnit.DAYS.between(startDate, endDate) + 1 > policy.getMaxConsecutiveDays()) {
            throw new BusinessException("Leave span exceeds maximum consecutive days allowed by policy");
        }
    }

    private Specification<LeaveRequest> scopedSpec(String scopePermission, String search,
                                                   Map<String, String> filters, Boolean activeOnly,
                                                   String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<LeaveRequest> spec = SpecificationBuilder.build(LeaveRequest.class, search,
                filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(scopePermission);
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        if (allowed == null) return spec;
        Set<Long> scoped = new HashSet<>(allowed);
        if (ownId != null) scoped.add(ownId);
        if (scoped.isEmpty()) return spec.and((root, query, cb) -> cb.disjunction());
        Set<Long> finalScope = scoped;
        return spec.and((root, query, cb) -> root.get("employeeId").in(finalScope));
    }

    private Map<String, Object> enrichRequest(LeaveRequest request, LeaveType leaveType) {
        Map<String, Object> view = toView(request);
        view.put("leaveTypeCode", leaveType == null ? null : leaveType.getCode());
        view.put("leaveTypeName", leaveType == null ? null : leaveType.getName());
        return view;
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

    public static Map<String, Object> toView(Object entity) {
        Map<String, Object> view = new LinkedHashMap<>();
        Class<?> current = entity.getClass();
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    view.put(field.getName(), field.get(entity));
                } catch (IllegalAccessException ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return view;
    }

    private static Set<String> ALL_STATUSES() {
        return Set.of("PENDING", "APPROVED", "REJECTED", "CANCELLED", "RETURNED");
    }

    private static Map.Entry<String, Function<Object, Object>> column(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }

    @Getter
    @Setter
    public static class ApplyRequest {
        private Long employeeId;
        @NotNull(message = "leaveTypeId is required")
        private Long leaveTypeId;
        @NotNull(message = "startDate is required")
        private LocalDate startDate;
        @NotNull(message = "endDate is required")
        private LocalDate endDate;
        private boolean halfDay;
        private String halfDaySession;
        private String reason;
        private Boolean excludeHolidays;
    }
}
