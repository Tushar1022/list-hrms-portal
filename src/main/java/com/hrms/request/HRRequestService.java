package com.hrms.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.hrms.approval.ApprovalService;
import com.hrms.audit.AuditService;
import com.hrms.common.*;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.*;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.PermissionMatcher;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import jakarta.validation.constraints.NotBlank;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class HRRequestService {

    private static final String VIEW_OWN = "REQUEST.VIEW.OWN";
    private static final String APPROVE = "REQUEST.APPROVE.DEPARTMENT";
    private static final String DOC_TYPE = "HR_REQUEST";
    private static final Set<String> OPEN_STATUSES = Set.of("PENDING", "IN_PROGRESS", "RETURNED");

    private final HRRequestRepository requestRepository;
    private final RequestTypeRepository typeRepository;
    private final RequestCommentRepository commentRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final ApprovalService approvalService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public HRRequestService(HRRequestRepository requestRepository,
                            RequestTypeRepository typeRepository,
                            RequestCommentRepository commentRepository,
                            EmployeeRepository employeeRepository,
                            UserAccountRepository userAccountRepository,
                            UserRoleRepository userRoleRepository,
                            RoleRepository roleRepository,
                            RolePermissionRepository rolePermissionRepository,
                            PermissionRepository permissionRepository,
                            ApprovalService approvalService,
                            NotificationService notificationService,
                            AuditService auditService,
                            DataScopeHelper dataScopeHelper) {
        this.requestRepository = requestRepository;
        this.typeRepository = typeRepository;
        this.commentRepository = commentRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
        this.approvalService = approvalService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public HRRequest submit(SubmitRequest request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        verifyOwnOrScope(employeeId);
        RequestType type = typeRepository.findById(request.getRequestTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("RequestType", request.getRequestTypeId()));
        if (!type.isActive()) throw new BusinessException("Request type is inactive");
        if (request.getSubject() == null || request.getSubject().isBlank()) {
            throw new BusinessException("subject is required");
        }
        HRRequest entity = new HRRequest();
        entity.setEmployeeId(employeeId);
        entity.setRequestTypeId(type.getId());
        entity.setSubject(request.getSubject().trim());
        entity.setDescription(request.getDescription());
        entity.setPriority(normalizePriority(request.getPriority()));
        entity.setStatus("PENDING");
        entity.setAttachmentId(request.getAttachmentId());
        entity.setDueDate(type.getSlaDays() > 0 ? LocalDate.now().plusDays(type.getSlaDays()) : null);
        HRRequest saved = requestRepository.save(entity);
        auditService.logCurrent("CREATE", "HR_REQUEST", saved.getId(), "Submitted HR request: " + saved.getSubject());
        if (type.isRequiresApproval()) {
            approvalService.initiate(DOC_TYPE, saved.getId(), principal.getId(), saved.getSubject());
        }
        notifyEmployee(employeeId, "REQUEST", "HR request submitted",
                "Your request '" + saved.getSubject() + "' has been submitted.", "/requests/" + saved.getId());
        notifyHrUsers("New HR request submitted",
                "Request #" + saved.getId() + " (" + saved.getSubject() + ") requires attention.",
                "/requests/work-queue");
        return saved;
    }

    @Transactional(readOnly = true)
    public HRRequest getForCurrentUser(Long id) {
        HRRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("HRRequest", id));
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, request.getEmployeeId());
        return request;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(String search, Map<String, String> filters, Boolean activeOnly,
                                                  String dateField, LocalDate fromDate, LocalDate toDate,
                                                  int page, int size, String sortBy, String sortDir) {
        Specification<HRRequest> spec = scopedSpec(search, filters, activeOnly, dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "createdAt"));
        Page<HRRequest> result = requestRepository.findAll(spec, pageable);
        Map<Long, RequestType> types = typeRepository.findAll().stream().collect(Collectors.toMap(RequestType::getId, t -> t));
        List<Map<String, Object>> rows = result.getContent().stream().map(r -> enrich(r, types.get(r.getRequestTypeId()))).toList();
        return new PageResponse<>(rows, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional
    public HRRequest decide(Long id, String decision, String comments) {
        HRRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("HRRequest", id));
        if (!OPEN_STATUSES.contains(request.getStatus())) {
            throw new BusinessException("Only pending or in-progress requests can be decided");
        }
        String result = approvalService.decide(DOC_TYPE, id, decision, comments, APPROVE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        if ("APPROVED".equals(normalized) || "REJECTED".equals(normalized) || "RETURNED".equals(normalized)) {
            request.setStatus(normalized);
            request.setDecidedAt(LocalDateTime.now());
            request.setResolutionNotes(comments);
        } else {
            request.setStatus("IN_PROGRESS");
            request.setResolutionNotes(comments);
        }
        HRRequest saved = requestRepository.save(request);
        auditService.logStatus("DECIDE_" + normalized, "HR_REQUEST", id, "HR request decision: " + normalized);
        notifyEmployee(request.getEmployeeId(), "REQUEST", "HR request " + normalized.toLowerCase(),
                "Your request '" + request.getSubject() + "' was " + normalized.toLowerCase() + (comments == null || comments.isBlank() ? "" : ": " + comments),
                "/requests/" + id);
        return saved;
    }

    @Transactional
    public RequestComment addComment(Long requestId, AddCommentRequest payload) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        HRRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("HRRequest", requestId));
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, request.getEmployeeId());
        if (payload.getComment() == null || payload.getComment().isBlank()) {
            throw new BusinessException("comment is required");
        }
        if (payload.isInternal() && !principal.hasPermission(APPROVE)) {
            throw new AccessDeniedException("Only approvers can add internal comments");
        }
        RequestComment comment = new RequestComment();
        comment.setRequestId(requestId);
        comment.setAuthorId(principal.getId());
        comment.setAuthorName(principal.getFullName() != null ? principal.getFullName() : principal.getUsername());
        comment.setComment(payload.getComment().trim());
        comment.setInternal(payload.isInternal());
        RequestComment saved = commentRepository.save(comment);
        auditService.logCurrent("COMMENT", "HR_REQUEST", requestId, "Comment added to HR request #" + requestId);
        if (!principal.getId().equals(resolveRequesterUserId(request.getEmployeeId()))) {
            notifyEmployee(request.getEmployeeId(), "REQUEST", "New comment on your HR request",
                    "A new comment was added to '" + request.getSubject() + "'.", "/requests/" + requestId);
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> comments(Long requestId) {
        HRRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("HRRequest", requestId));
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, request.getEmployeeId());
        boolean canSeeInternal = UserDetailsServiceImpl.current().hasPermission(APPROVE);
        return commentRepository.findByRequestIdOrderByCreatedAtAsc(requestId).stream()
                .filter(c -> canSeeInternal || !c.isInternal())
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> workQueue() {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(APPROVE);
        List<String> statuses = List.of("PENDING", "IN_PROGRESS");
        List<HRRequest> requests = allowed == null
                ? requestRepository.findByStatusInOrderByCreatedAtAsc(statuses)
                : allowed.isEmpty() ? List.of() : requestRepository.findByStatusInAndEmployeeIdInOrderByCreatedAtAsc(statuses, allowed);
        Map<Long, RequestType> types = typeRepository.findAll().stream().collect(Collectors.toMap(RequestType::getId, t -> t));
        Map<Long, Employee> employees = employeeMap(requests);
        return requests.stream().map(r -> enrichQueue(r, types.get(r.getRequestTypeId()), employees.get(r.getEmployeeId()))).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> agingReport() {
        LocalDate today = LocalDate.now();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("REQUEST.REPORT.VIEW");
        List<HRRequest> overdue = requestRepository.findByStatusNotInAndDueDateBefore(List.of("CLOSED", "APPROVED", "REJECTED"), today).stream()
                .filter(r -> allowed == null || allowed.contains(r.getEmployeeId()))
                .filter(r -> r.getDueDate() != null)
                .toList();
        Map<Long, RequestType> types = typeRepository.findAll().stream().collect(Collectors.toMap(RequestType::getId, t -> t));
        Map<Long, Employee> employees = employeeMap(overdue);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HRRequest r : overdue) {
            Map<String, Object> row = enrich(r, types.get(r.getRequestTypeId()));
            Employee e = employees.get(r.getEmployeeId());
            row.put("employeeName", e == null ? null : e.getFullName());
            row.put("daysOpen", ChronoUnit.DAYS.between(r.getCreatedAt() == null ? today : r.getCreatedAt().toLocalDate(), today));
            row.put("daysOverdue", ChronoUnit.DAYS.between(r.getDueDate(), today));
            rows.add(row);
        }
        rows.sort(Comparator.comparing((Map<String, Object> m) -> ((Number) m.get("daysOverdue")).longValue()).reversed());
        return rows;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportAgingReport() {
        List<Map<String, Object>> rows = agingReport();
        return CsvExporter.csv("hr-request-aging.csv", rows,
                col("Request ID", "id"),
                col("Employee", "employeeName"),
                col("Subject", "subject"),
                col("Type", "requestTypeName"),
                col("Status", "status"),
                col("Priority", "priority"),
                col("Due Date", "dueDate"),
                col("Days Open", "daysOpen"),
                col("Days Overdue", "daysOverdue"));
    }

    private Specification<HRRequest> scopedSpec(String search, Map<String, String> filters, Boolean activeOnly,
                                                String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<HRRequest> spec = SpecificationBuilder.build(HRRequest.class, search, filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(VIEW_OWN);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (allowed == null) return spec;
        Set<Long> scoped = new HashSet<>(allowed);
        if (principal.getEmployeeId() != null) scoped.add(principal.getEmployeeId());
        if (scoped.isEmpty()) return spec.and((root, query, cb) -> cb.disjunction());
        return spec.and((root, query, cb) -> root.get("employeeId").in(scoped));
    }

    private void verifyOwnOrScope(Long employeeId) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) return;
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, employeeId);
    }

    private String normalizePriority(String priority) {
        if (priority == null || priority.isBlank()) return "MEDIUM";
        String p = priority.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(p)) {
            throw new BusinessException("Invalid priority: " + priority);
        }
        return p;
    }

    private void notifyEmployee(Long employeeId, String category, String title, String message, String link) {
        userAccountRepository.findByEmployeeId(employeeId)
                .ifPresent(account -> notificationService.notify(account.getId(), category, title, message, link));
    }

    private Long resolveRequesterUserId(Long employeeId) {
        return userAccountRepository.findByEmployeeId(employeeId).map(UserAccount::getId).orElse(null);
    }

    private void notifyHrUsers(String title, String message, String link) {
        Set<Long> notified = new HashSet<>();
        for (UserRole ur : userRoleRepository.findAll()) {
            if (!ur.isActive()) continue;
            Role role = roleRepository.findById(ur.getRoleId()).orElse(null);
            if (role == null || !role.isActive()) continue;
            boolean hasPermission = rolePermissionRepository.findByRoleId(role.getId()).stream()
                    .map(rp -> permissionRepository.findById(rp.getPermissionId()).orElse(null))
                    .filter(Objects::nonNull)
                    .anyMatch(p -> PermissionMatcher.hasPermission(Set.of(p.getCode()), APPROVE));
            if (hasPermission && notified.add(ur.getUserId())) {
                notificationService.notify(ur.getUserId(), "REQUEST", title, message, link);
            }
        }
    }

    private Map<Long, Employee> employeeMap(List<HRRequest> requests) {
        Set<Long> ids = requests.stream().map(HRRequest::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        return employeeRepository.findAllById(ids).stream().collect(Collectors.toMap(Employee::getId, e -> e));
    }

    private Map<String, Object> enrich(HRRequest request, RequestType type) {
        Map<String, Object> view = toView(request);
        view.put("requestTypeName", type == null ? null : type.getName());
        view.put("requestTypeCode", type == null ? null : type.getCode());
        return view;
    }

    private Map<String, Object> enrichQueue(HRRequest request, RequestType type, Employee employee) {
        Map<String, Object> view = enrich(request, type);
        view.put("employeeName", employee == null ? null : employee.getFullName());
        view.put("employeeCode", employee == null ? null : employee.getEmployeeCode());
        return view;
    }

    private Map<String, Object> toView(Object entity) {
        Map<String, Object> view = new LinkedHashMap<>();
        Class<?> current = entity.getClass();
        while (current != null && current != Object.class) {
            for (java.lang.reflect.Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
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

    private static Map.Entry<String, Function<Object, Object>> col(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }

    @Getter
    @Setter
    public static class SubmitRequest {
        private Long employeeId;
        @NotNull(message = "requestTypeId is required")
        private Long requestTypeId;
        @NotBlank(message = "subject is required")
        private String subject;
        private String description;
        private String priority;
        private Long attachmentId;
    }

    @Getter
    @Setter
    public static class AddCommentRequest {
        @NotBlank(message = "comment is required")
        private String comment;
        @JsonAlias("isInternal")
        private boolean internal;
    }

    @Getter
    @Setter
    public static class DecideRequest {
        @NotBlank(message = "decision is required")
        private String decision;
        private String comments;
    }
}
