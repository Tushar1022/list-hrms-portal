package com.hrms.reimbursement;

import com.hrms.approval.ApprovalAction;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ExpenseClaimService {

    private static final String VIEW_OWN = "REIMBURSEMENT.VIEW.OWN";
    private static final String MANAGER_APPROVE = "REIMBURSEMENT.APPROVE.REPORTING_LINE";
    private static final String FINANCE_UPDATE = "REIMBURSEMENT.PAYMENT.UPDATE";
    private static final String REPORT_VIEW = "REIMBURSEMENT.REPORT.VIEW";
    private static final String DOC_TYPE = "REIMBURSEMENT";

    private final ExpenseClaimRepository claimRepository;
    private final ExpenseLineRepository lineRepository;
    private final ExpenseCategoryRepository categoryRepository;
    private final ExpensePolicyRepository policyRepository;
    private final ReimbursementPaymentRepository paymentRepository;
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

    public ExpenseClaimService(ExpenseClaimRepository claimRepository,
                               ExpenseLineRepository lineRepository,
                               ExpenseCategoryRepository categoryRepository,
                               ExpensePolicyRepository policyRepository,
                               ReimbursementPaymentRepository paymentRepository,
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
        this.claimRepository = claimRepository;
        this.lineRepository = lineRepository;
        this.categoryRepository = categoryRepository;
        this.policyRepository = policyRepository;
        this.paymentRepository = paymentRepository;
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
    public ExpenseClaim submitClaim(SubmitClaimRequest request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        verifyOwnOrScope(employeeId);
        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new BusinessException("At least one expense line is required");
        }
        ExpenseCategory category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("ExpenseCategory", request.getCategoryId()));
        if (!category.isActive()) throw new BusinessException("Expense category is inactive");
        LocalDate claimDate = request.getClaimDate() != null ? request.getClaimDate() : LocalDate.now();
        ExpensePolicy policy = resolvePolicy(category.getId(), claimDate);
        BigDecimal total = BigDecimal.ZERO;
        for (LineInput line : request.getLines()) {
            if (line.getAmount() == null || line.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Each expense line amount must be greater than zero");
            }
            if (line.getExpenseDate() == null) throw new BusinessException("expenseDate is required for each line");
            if (line.getDescription() == null || line.getDescription().isBlank()) {
                throw new BusinessException("description is required for each line");
            }
            if ((category.isRequiresReceipt() || (policy != null && policy.isReceiptRequired()))
                    && line.getReceiptFileId() == null) {
                throw new BusinessException("Receipt is required for this expense category");
            }
            if (policy != null && policy.getMaxPerLineAmount() != null
                    && line.getAmount().compareTo(policy.getMaxPerLineAmount()) > 0) {
                throw new BusinessException("Expense line exceeds policy maximum per line of " + policy.getMaxPerLineAmount());
            }
            total = total.add(line.getAmount());
        }
        total = money(total);
        if (total.compareTo(BigDecimal.ZERO) <= 0) throw new BusinessException("Total amount must be greater than zero");
        if (category.getMaxAmount() != null && total.compareTo(category.getMaxAmount()) > 0) {
            throw new BusinessException("Claim exceeds category maximum of " + category.getMaxAmount());
        }
        if (policy != null && policy.getMaxClaimAmount() != null && total.compareTo(policy.getMaxClaimAmount()) > 0) {
            throw new BusinessException("Claim exceeds policy maximum of " + policy.getMaxClaimAmount());
        }

        ExpenseClaim claim = new ExpenseClaim();
        claim.setClaimNumber(generateClaimNumber(claimDate.getYear()));
        claim.setEmployeeId(employeeId);
        claim.setCategoryId(category.getId());
        claim.setTitle(request.getTitle() == null || request.getTitle().isBlank()
                ? category.getName() + " claim " + claimDate : request.getTitle().trim());
        claim.setPurpose(request.getPurpose());
        claim.setTotalAmount(total);
        claim.setClaimDate(claimDate);
        claim.setPaymentMode(request.getPaymentMode() == null || request.getPaymentMode().isBlank()
                ? "REIMBURSEMENT" : request.getPaymentMode().trim().toUpperCase(Locale.ROOT));
        claim.setStatus("SUBMITTED");
        ExpenseClaim saved = claimRepository.save(claim);
        for (LineInput input : request.getLines()) {
            ExpenseLine line = new ExpenseLine();
            line.setClaimId(saved.getId());
            line.setExpenseDate(input.getExpenseDate());
            line.setDescription(input.getDescription().trim());
            line.setAmount(money(input.getAmount()));
            line.setReceiptFileId(input.getReceiptFileId());
            lineRepository.save(line);
        }
        auditService.logCurrent("CREATE", "EXPENSE_CLAIM", saved.getId(), "Submitted expense claim " + saved.getClaimNumber());
        approvalService.initiate(DOC_TYPE, saved.getId(), principal.getId(), saved.getClaimNumber() + ": " + saved.getTitle());
        notifyEmployee(employeeId, "REIMBURSEMENT", "Expense claim submitted",
                "Your claim " + saved.getClaimNumber() + " for " + saved.getTotalAmount() + " was submitted.",
                "/reimbursement/claims/" + saved.getId());
        notifyEmployeesWithPermission(FINANCE_UPDATE, "Expense claim submitted",
                "Claim " + saved.getClaimNumber() + " has been submitted for review.", "/reimbursement/claims/" + saved.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public ExpenseClaim getForCurrentUser(Long id) {
        ExpenseClaim claim = claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ExpenseClaim", id));
        dataScopeHelper.verifyEmployeeAccess(VIEW_OWN, claim.getEmployeeId());
        return claim;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> claimDetails(Long id) {
        ExpenseClaim claim = getForCurrentUser(id);
        Map<String, Object> view = toView(claim);
        view.put("lines", lineRepository.findByClaimIdOrderByIdAsc(id).stream().map(this::toView).toList());
        view.put("payments", paymentRepository.findByClaimId(id).stream().map(this::toView).toList());
        categoryRepository.findById(claim.getCategoryId()).ifPresent(c -> view.put("categoryName", c.getName()));
        return view;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listClaims(String search, Map<String, String> filters, Boolean activeOnly,
                                                        String dateField, LocalDate fromDate, LocalDate toDate,
                                                        int page, int size, String sortBy, String sortDir) {
        Specification<ExpenseClaim> spec = scopedSpec(VIEW_OWN, search, filters, activeOnly, dateField, fromDate, toDate);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy != null && !sortBy.isBlank() ? sortBy : "createdAt"));
        Page<ExpenseClaim> result = claimRepository.findAll(spec, pageable);
        Map<Long, String> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, ExpenseCategory::getName));
        Map<Long, String> employees = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getFullName));
        List<Map<String, Object>> rows = result.getContent().stream().map(claim -> {
            Map<String, Object> view = toView(claim);
            view.put("categoryName", categories.get(claim.getCategoryId()));
            view.put("employeeName", employees.get(claim.getEmployeeId()));
            return view;
        }).toList();
        return new PageResponse<>(rows, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional
    public ExpenseClaim managerDecide(Long id, String decision, String comments) {
        ExpenseClaim claim = claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ExpenseClaim", id));
        if (!"SUBMITTED".equals(claim.getStatus())) {
            throw new BusinessException("Only submitted claims can be decided by the manager");
        }
        String result = approvalService.decide(DOC_TYPE, id, decision, comments, MANAGER_APPROVE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if ("APPROVED".equals(normalized)) {
            claim.setStatus("MANAGER_APPROVED");
            claim.setManagerApprovedBy(principal.getId());
            claim.setManagerApprovedAt(LocalDateTime.now());
            notifyEmployeesWithPermission(FINANCE_UPDATE, "Expense claim ready for finance verification",
                    "Claim " + claim.getClaimNumber() + " was approved by the manager and awaits finance verification.",
                    "/reimbursement/finance-queue");
        } else if ("REJECTED".equals(normalized) || "RETURNED".equals(normalized)) {
            claim.setStatus(normalized);
            claim.setRejectionReason(comments);
        }
        ExpenseClaim saved = claimRepository.save(claim);
        auditService.logStatus("MANAGER_DECIDE_" + normalized, "EXPENSE_CLAIM", id,
                "Manager decision on claim " + claim.getClaimNumber() + ": " + normalized);
        notifyEmployee(claim.getEmployeeId(), "REIMBURSEMENT", "Expense claim " + normalized.toLowerCase(),
                "Your claim " + claim.getClaimNumber() + " was " + normalized.toLowerCase(),
                "/reimbursement/claims/" + id);
        return saved;
    }

    @Transactional
    public ExpenseClaim financeVerify(Long id, String decision, String comments) {
        ExpenseClaim claim = claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ExpenseClaim", id));
        if (!"MANAGER_APPROVED".equals(claim.getStatus())) {
            throw new BusinessException("Only manager-approved claims can be finance verified");
        }
        List<ApprovalAction> history = approvalService.history(DOC_TYPE, id);
        boolean hasPending = history.stream().anyMatch(a -> "PENDING".equals(a.getDecision()));
        String normalized;
        if (hasPending) {
            String result = approvalService.decide(DOC_TYPE, id, decision, comments, FINANCE_UPDATE);
            normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        } else {
            normalized = validateDecision(decision);
            auditService.logStatus("APPROVAL_" + normalized, "EXPENSE_CLAIM", id,
                    "Finance verification of claim " + claim.getClaimNumber() + ": " + normalized);
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if ("APPROVED".equals(normalized)) {
            boolean stillPending = approvalService.history(DOC_TYPE, id).stream()
                    .anyMatch(a -> "PENDING".equals(a.getDecision()));
            if (!stillPending) {
                claim.setStatus("FINANCE_VERIFIED");
                claim.setFinanceVerifiedBy(principal.getId());
                claim.setFinanceVerifiedAt(LocalDateTime.now());
            }
        } else if ("REJECTED".equals(normalized) || "RETURNED".equals(normalized)) {
            claim.setStatus(normalized);
            claim.setRejectionReason(comments);
        }
        ExpenseClaim saved = claimRepository.save(claim);
        auditService.logStatus("FINANCE_VERIFY_" + normalized, "EXPENSE_CLAIM", id,
                "Finance verification on claim " + claim.getClaimNumber() + ": " + normalized);
        notifyEmployee(claim.getEmployeeId(), "REIMBURSEMENT", "Expense claim " + normalized.toLowerCase(),
                "Your claim " + claim.getClaimNumber() + " finance verification: " + normalized.toLowerCase(),
                "/reimbursement/claims/" + id);
        return saved;
    }

    @Transactional
    public ReimbursementPayment recordPayment(Long id, String referenceNumber, LocalDate paymentDate, String remarks) {
        ExpenseClaim claim = claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ExpenseClaim", id));
        if (!"FINANCE_VERIFIED".equals(claim.getStatus())) {
            throw new BusinessException("Only finance-verified claims can be paid");
        }
        if (referenceNumber == null || referenceNumber.isBlank()) {
            throw new BusinessException("referenceNumber is required");
        }
        ReimbursementPayment payment = new ReimbursementPayment();
        payment.setClaimId(id);
        payment.setEmployeeId(claim.getEmployeeId());
        payment.setAmount(claim.getTotalAmount());
        payment.setPaymentDate(paymentDate != null ? paymentDate : LocalDate.now());
        payment.setPaymentMode(claim.getPaymentMode());
        payment.setReferenceNumber(referenceNumber.trim());
        payment.setStatus("PROCESSED");
        payment.setRemarks(remarks);
        ReimbursementPayment saved = paymentRepository.save(payment);
        claim.setStatus("PAID");
        claim.setPaymentReference(saved.getReferenceNumber());
        claim.setPaymentDate(saved.getPaymentDate());
        claimRepository.save(claim);
        auditService.logStatus("PAYMENT", "EXPENSE_CLAIM", id,
                "Recorded payment " + saved.getReferenceNumber() + " for claim " + claim.getClaimNumber());
        Long userId = userAccountRepository.findByEmployeeId(claim.getEmployeeId()).map(UserAccount::getId).orElse(null);
        notificationService.notify(userId, "REIMBURSEMENT", "Expense claim paid",
                "Your claim " + claim.getClaimNumber() + " of " + claim.getTotalAmount() + " has been paid.",
                "/reimbursement/claims/" + id);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> managerQueue() {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(MANAGER_APPROVE);
        List<ExpenseClaim> claims = allowed == null
                ? claimRepository.findByStatusInOrderByCreatedAtAsc(List.of("SUBMITTED"))
                : allowed.isEmpty() ? List.of() : claimRepository.findByStatusInAndEmployeeIdInOrderByCreatedAtAsc(List.of("SUBMITTED"), allowed);
        return decorateQueue(claims);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> financeQueue() {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(FINANCE_UPDATE);
        List<ExpenseClaim> claims = allowed == null
                ? claimRepository.findByStatusInOrderByCreatedAtAsc(List.of("MANAGER_APPROVED"))
                : allowed.isEmpty() ? List.of() : claimRepository.findByStatusInAndEmployeeIdInOrderByCreatedAtAsc(List.of("MANAGER_APPROVED"), allowed);
        return decorateQueue(claims);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(VIEW_OWN);
        List<ExpenseClaim> claims = allowed == null
                ? claimRepository.findAll()
                : allowed.isEmpty() ? List.of() : claimRepository.findByEmployeeIdInOrderByCreatedAtDesc(allowed);
        Map<String, Map<String, Object>> byStatus = new LinkedHashMap<>();
        for (ExpenseClaim claim : claims) {
            Map<String, Object> bucket = byStatus.computeIfAbsent(claim.getStatus(), s -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("status", s);
                entry.put("count", 0);
                entry.put("totalAmount", BigDecimal.ZERO);
                return entry;
            });
            bucket.put("count", (Integer) bucket.get("count") + 1);
            bucket.put("totalAmount", money(((BigDecimal) bucket.get("totalAmount")).add(
                    claim.getTotalAmount() == null ? BigDecimal.ZERO : claim.getTotalAmount())));
        }
        BigDecimal totalClaimed = claims.stream().map(ExpenseClaim::getTotalAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPaid = claims.stream().filter(c -> "PAID".equals(c.getStatus()))
                .map(ExpenseClaim::getTotalAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalClaims", claims.size());
        result.put("totalClaimed", money(totalClaimed));
        result.put("totalPaid", money(totalPaid));
        result.put("byStatus", new ArrayList<>(byStatus.values()));
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> reports(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null ? to : LocalDate.now();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(REPORT_VIEW);
        List<ExpenseClaim> claims = allowed == null
                ? claimRepository.findByClaimDateBetween(start, end)
                : allowed.isEmpty() ? List.of() : claimRepository.findByClaimDateBetweenAndEmployeeIdIn(start, end, allowed);
        List<ReimbursementPayment> payments = allowed == null
                ? paymentRepository.findByPaymentDateBetween(start, end)
                : allowed.isEmpty() ? List.of() : paymentRepository.findByPaymentDateBetweenAndEmployeeIdIn(start, end, allowed);
        Map<Long, String> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, ExpenseCategory::getName));
        Map<Long, String> employees = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getFullName));
        List<Map<String, Object>> claimRows = claims.stream().map(c -> {
            Map<String, Object> row = toView(c);
            row.put("categoryName", categories.get(c.getCategoryId()));
            row.put("employeeName", employees.get(c.getEmployeeId()));
            return row;
        }).toList();
        BigDecimal claimTotal = claims.stream().map(ExpenseClaim::getTotalAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paymentTotal = payments.stream().map(ReimbursementPayment::getAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("from", start);
        result.put("to", end);
        result.put("claimCount", claims.size());
        result.put("claimTotal", money(claimTotal));
        result.put("paymentCount", payments.size());
        result.put("paymentTotal", money(paymentTotal));
        result.put("claims", claimRows);
        result.put("payments", payments.stream().map(this::toView).toList());
        return result;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportReport(LocalDate from, LocalDate to) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) reports(from, to).get("claims");
        return CsvExporter.csv("reimbursement-report.csv", rows,
                col("Claim Number", "claimNumber"),
                col("Employee", "employeeName"),
                col("Category", "categoryName"),
                col("Title", "title"),
                col("Claim Date", "claimDate"),
                col("Amount", "totalAmount"),
                col("Payment Mode", "paymentMode"),
                col("Status", "status"),
                col("Payment Reference", "paymentReference"),
                col("Payment Date", "paymentDate"));
    }

    private Specification<ExpenseClaim> scopedSpec(String permission, String search, Map<String, String> filters,
                                                   Boolean activeOnly, String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<ExpenseClaim> spec = SpecificationBuilder.build(ExpenseClaim.class, search, filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(permission);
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

    private ExpensePolicy resolvePolicy(Long categoryId, LocalDate claimDate) {
        return policyRepository.findByCategoryIdAndActiveTrue(categoryId).stream()
                .filter(p -> p.getEffectiveFrom() == null || !p.getEffectiveFrom().isAfter(claimDate))
                .max(Comparator.comparing(p -> p.getEffectiveFrom() == null ? LocalDate.MIN : p.getEffectiveFrom()))
                .orElse(null);
    }

    private String generateClaimNumber(int year) {
        String prefix = "CLM-" + year + "-";
        long next = claimRepository.countByClaimNumberStartingWith(prefix) + 1;
        while (true) {
            String candidate = prefix + String.format("%04d", next);
            if (claimRepository.findByClaimNumber(candidate).isEmpty()) return candidate;
            next++;
        }
    }

    private String validateDecision(String decision) {
        String normalized = decision == null ? "" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "RETURNED").contains(normalized)) {
            throw new BusinessException("Decision must be APPROVED, REJECTED, or RETURNED");
        }
        return normalized;
    }

    private List<Map<String, Object>> decorateQueue(List<ExpenseClaim> claims) {
        Map<Long, String> employees = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getFullName));
        Map<Long, String> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, ExpenseCategory::getName));
        return claims.stream().map(claim -> {
            Map<String, Object> view = toView(claim);
            view.put("employeeName", employees.get(claim.getEmployeeId()));
            view.put("categoryName", categories.get(claim.getCategoryId()));
            return view;
        }).toList();
    }

    private void notifyEmployee(Long employeeId, String category, String title, String message, String link) {
        userAccountRepository.findByEmployeeId(employeeId)
                .ifPresent(account -> notificationService.notify(account.getId(), category, title, message, link));
    }

    private void notifyEmployeesWithPermission(String permission, String title, String message, String link) {
        Set<Long> notified = new HashSet<>();
        for (UserRole ur : userRoleRepository.findAll()) {
            if (!ur.isActive()) continue;
            Role role = roleRepository.findById(ur.getRoleId()).orElse(null);
            if (role == null || !role.isActive()) continue;
            boolean hasPermission = rolePermissionRepository.findByRoleId(role.getId()).stream()
                    .map(rp -> permissionRepository.findById(rp.getPermissionId()).orElse(null))
                    .filter(Objects::nonNull)
                    .anyMatch(p -> PermissionMatcher.hasPermission(Set.of(p.getCode()), permission));
            if (hasPermission && notified.add(ur.getUserId())) {
                notificationService.notify(ur.getUserId(), "REIMBURSEMENT", title, message, link);
            }
        }
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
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
    public static class LineInput {
        @NotNull(message = "expenseDate is required")
        private LocalDate expenseDate;
        @NotBlank(message = "description is required")
        private String description;
        @NotNull(message = "amount is required")
        private BigDecimal amount;
        private Long receiptFileId;
    }

    @Getter
    @Setter
    public static class SubmitClaimRequest {
        private Long employeeId;
        @NotNull(message = "categoryId is required")
        private Long categoryId;
        private String title;
        private String purpose;
        private LocalDate claimDate;
        private String paymentMode;
        @NotNull(message = "lines are required")
        private List<LineInput> lines;
    }

    @Getter
    @Setter
    public static class DecideRequest {
        @NotBlank(message = "decision is required")
        private String decision;
        private String comments;
    }

    @Getter
    @Setter
    public static class PaymentRequest {
        @NotBlank(message = "referenceNumber is required")
        private String referenceNumber;
        private LocalDate paymentDate;
        private String remarks;
    }
}
