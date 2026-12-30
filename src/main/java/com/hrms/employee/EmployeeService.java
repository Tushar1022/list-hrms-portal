package com.hrms.employee;

import com.hrms.common.*;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

@Service
public class EmployeeService extends CrudService<Employee> {

    public static final String SENSITIVE_PERMISSION = "EMPLOYEE.VIEW.SENSITIVE";
    public static final String SCOPE_PERMISSION = "EMPLOYEE.VIEW.OWN";

    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "panNumber", "aadhaarNumber", "bankAccountNumber", "bankIfsc");
    private static final Set<String> MASKED_FIELDS = Set.of("panNumber", "aadhaarNumber", "bankAccountNumber", "bankIfsc");
    private static final Set<String> DIRECTORY_FIELDS = Set.of("id", "employeeCode", "firstName", "lastName",
            "fullName", "workEmail", "mobile", "joiningDate", "confirmationDate", "employmentType",
            "employmentStatus", "departmentId", "designationId", "locationId", "teamId",
            "reportingManagerId", "extension", "photoPath", "active");
    private static final Set<String> AUDITED_FIELDS = Set.of("employeeCode", "firstName", "lastName", "fullName",
            "workEmail", "personalEmail", "mobile", "dateOfBirth", "gender", "bloodGroup", "maritalStatus",
            "nationality", "panNumber", "aadhaarNumber", "bankName", "bankAccountNumber", "bankIfsc",
            "joiningDate", "confirmationDate", "employmentType", "employmentStatus", "departmentId",
            "designationId", "locationId", "teamId", "reportingManagerId", "extension", "photoPath", "address");
    private static final Set<String> EMPLOYMENT_FIELDS = Set.of("departmentId", "designationId", "locationId",
            "teamId", "reportingManagerId", "employmentStatus", "employmentType", "joiningDate", "confirmationDate");
    private static final Set<String> IMMUTABLE_IMPORT_FIELDS = Set.of("id", "createdat", "updatedat",
            "createdby", "updatedby", "active");

    private final EmployeeRepository employeeRepository;
    private final EmploymentRecordRepository employmentRecordRepository;
    private final EmployeeChangeHistoryRepository changeHistoryRepository;
    private final DataScopeHelper dataScopeHelper;
    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;

    public EmployeeService(EmployeeRepository employeeRepository,
                           EmploymentRecordRepository employmentRecordRepository,
                           EmployeeChangeHistoryRepository changeHistoryRepository,
                           DataScopeHelper dataScopeHelper,
                           UserAccountRepository userAccountRepository,
                           NotificationService notificationService) {
        super(employeeRepository, Employee.class, "Employee");
        this.employeeRepository = employeeRepository;
        this.employmentRecordRepository = employmentRecordRepository;
        this.changeHistoryRepository = changeHistoryRepository;
        this.dataScopeHelper = dataScopeHelper;
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public Employee create(Employee entity) {
        validateRequired(entity);
        ensureUniqueCode(null, entity.getEmployeeCode());
        ensureUniqueEmail(null, entity.getWorkEmail());
        deriveFullName(entity);
        Employee saved = super.create(entity);
        Map<String, Object> after = fieldsOf(saved);
        recordChanges(saved.getId(), null, after, "Employee created");
        createEmploymentRecord(saved.getId(), "JOINING", saved.getJoiningDate(), null, after,
                "Employee created with initial employment details");
        return saved;
    }

    @Override
    @Transactional
    public Employee update(Long id, Employee patch) {
        Employee existing = get(id);
        ensureUniqueCode(id, patch.getEmployeeCode());
        ensureUniqueEmail(id, patch.getWorkEmail());
        Map<String, Object> before = fieldsOf(existing);
        List<String> submittedSensitive = submittedSensitiveFields(existing, patch);
        if (!submittedSensitive.isEmpty() && !currentPrincipal().hasPermission(SENSITIVE_PERMISSION)) {
            throw new BusinessException("Permission " + SENSITIVE_PERMISSION + " is required to modify sensitive employee fields");
        }
        if (patch.getFullName() == null && (patch.getFirstName() != null || patch.getLastName() != null)) {
            String first = patch.getFirstName() != null ? patch.getFirstName() : existing.getFirstName();
            String last = patch.getLastName() != null ? patch.getLastName() : existing.getLastName();
            patch.setFullName(joinName(first, last));
        }
        Employee saved = super.update(id, patch);
        Map<String, Object> after = fieldsOf(saved);
        recordChanges(id, before, after, "Employee updated");
        if (!submittedSensitive.isEmpty()) {
            auditService.logSensitiveAccess(currentPrincipal().getUsername(), "EMPLOYEE", id,
                    String.join(",", submittedSensitive), "Sensitive employee fields modified");
        }
        recordEmploymentChange(id, before, after);
        return saved;
    }

    @Transactional
    public Employee changeManager(Long id, Long managerId) {
        Employee existing = get(id);
        if (managerId != null) {
            if (managerId.equals(id)) {
                throw new BusinessException("An employee cannot be their own reporting manager");
            }
            if (!employeeRepository.existsById(managerId)) {
                throw new BusinessException("Reporting manager not found");
            }
        }
        Employee patch = new Employee();
        patch.setReportingManagerId(managerId);
        Employee saved = update(id, patch);
        if (managerId != null) {
            userAccountRepository.findByEmployeeId(managerId).ifPresent(account ->
                    notificationService.notify(account.getId(), "EMPLOYEE",
                            "New direct report assigned",
                            (existing.getFullName() != null ? existing.getFullName() : "Employee #" + id)
                                    + " has been assigned to you as a direct report.",
                            "/employees/" + id));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getView(Long id) {
        Employee employee = get(id);
        UserPrincipal principal = currentPrincipal();
        if (!isOwn(principal, id)) {
            dataScopeHelper.verifyEmployeeAccess(SCOPE_PERMISSION, id);
        }
        boolean canViewSensitive = principal.hasPermission(SENSITIVE_PERMISSION);
        Map<String, Object> view = toView(employee, canViewSensitive);
        if (hasSensitiveData(employee)) {
            auditService.logSensitiveAccess(principal.getUsername(), "EMPLOYEE", id,
                    "panNumber,aadhaarNumber,bankAccountNumber,bankIfsc",
                    "Employee detail view" + (canViewSensitive ? " (full access)" : " (masked)"));
        }
        return view;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listView(String search, Map<String, String> filters,
                                                      Boolean activeOnly, String dateField,
                                                      LocalDate fromDate, LocalDate toDate,
                                                      int page, int size, String sortBy, String sortDir) {
        UserPrincipal principal = currentPrincipal();
        boolean canViewSensitive = principal.hasPermission(SENSITIVE_PERMISSION);
        Specification<Employee> spec = scopedSpec(search, sanitizeFilters(filters, canViewSensitive),
                activeOnly, dateField, fromDate, toDate);
        Page<Employee> result = repository.findAll(spec, pageable(page, size, sortBy, sortDir));
        List<Map<String, Object>> views = result.getContent().stream()
                .map(employee -> toView(employee, canViewSensitive)).toList();
        if (result.getContent().stream().anyMatch(this::hasSensitiveData)) {
            auditService.logSensitiveAccess(principal.getUsername(), "EMPLOYEE", null,
                    "panNumber,aadhaarNumber,bankAccountNumber,bankIfsc",
                    "Employee list view (" + views.size() + " records" + (canViewSensitive ? ", full access" : ", masked") + ")");
        }
        return new PageResponse<>(views, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> getDirectory(String search, Map<String, String> filters,
                                                          Boolean activeOnly, int page, int size,
                                                          String sortBy, String sortDir) {
        Specification<Employee> spec = scopedSpec(search, sanitizeFilters(filters, false), activeOnly,
                null, null, null);
        Page<Employee> result = repository.findAll(spec, pageable(page, size, sortBy, sortDir));
        List<Map<String, Object>> directory = result.getContent().stream()
                .map(employee -> project(fieldsOf(employee), DIRECTORY_FIELDS)).toList();
        return new PageResponse<>(directory, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> directReports(Long managerId) {
        get(managerId);
        UserPrincipal principal = currentPrincipal();
        if (!isOwn(principal, managerId)) {
            dataScopeHelper.verifyEmployeeAccess(SCOPE_PERMISSION, managerId);
        }
        return employeeRepository.findByReportingManagerId(managerId).stream()
                .filter(Employee::isActive)
                .filter(employee -> isOwn(principal, employee.getId())
                        || dataScopeHelper.canAccessEmployee(SCOPE_PERMISSION, employee.getId()))
                .map(employee -> project(fieldsOf(employee), DIRECTORY_FIELDS)).toList();
    }

    @Transactional
    public Map<String, Object> bulkImport(List<Map<String, Object>> rows) {
        if (rows == null) {
            throw new BusinessException("Import rows are required");
        }
        UserPrincipal principal = currentPrincipal();
        boolean canModifySensitive = principal.hasPermission(SENSITIVE_PERMISSION);
        int created = 0;
        int updated = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            String code = null;
            try {
                if (row == null || row.isEmpty()) {
                    throw new BusinessException("Row is empty");
                }
                Map<String, Object> normalized = normalizeRow(row);
                code = stringValue(normalized.get("employeecode"));
                if (normalized.keySet().stream().anyMatch(SENSITIVE_FIELDS::contains) && !canModifySensitive) {
                    throw new BusinessException("Permission " + SENSITIVE_PERMISSION
                            + " is required to import sensitive fields");
                }
                if (code == null || code.isBlank()) {
                    throw new BusinessException("employeeCode is required");
                }
                Optional<Employee> existing = employeeRepository.findByEmployeeCode(code.trim());
                if (existing.isPresent()) {
                    Employee patch = new Employee();
                    normalized.forEach((key, value) -> setField(patch, key, value));
                    update(existing.get().getId(), patch);
                    updated++;
                } else {
                    Employee entity = new Employee();
                    normalized.forEach((key, value) -> setField(entity, key, value));
                    create(entity);
                    created++;
                }
            } catch (Exception ex) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("row", i);
                error.put("employeeCode", code == null ? "" : code);
                error.put("message", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
                errors.add(error);
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", rows.size());
        summary.put("created", created);
        summary.put("updated", updated);
        summary.put("errorCount", errors.size());
        summary.put("errors", errors);
        return summary;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportCsv(String search, Map<String, String> filters, Boolean activeOnly,
                                            String dateField, LocalDate fromDate, LocalDate toDate) {
        UserPrincipal principal = currentPrincipal();
        boolean canViewSensitive = principal.hasPermission(SENSITIVE_PERMISSION);
        Specification<Employee> spec = scopedSpec(search, sanitizeFilters(filters, canViewSensitive),
                activeOnly, dateField, fromDate, toDate);
        List<Employee> employees = repository.findAll(spec, Sort.by(Sort.Direction.ASC, "id"));
        List<Map<String, Object>> rows = employees.stream()
                .map(employee -> toView(employee, canViewSensitive)).toList();
        if (employees.stream().anyMatch(this::hasSensitiveData)) {
            auditService.logSensitiveAccess(principal.getUsername(), "EMPLOYEE", null,
                    "panNumber,aadhaarNumber,bankAccountNumber,bankIfsc",
                    "Employee CSV export (" + rows.size() + " records"
                            + (canViewSensitive ? ", full access" : ", masked") + ")");
        }
        return CsvExporter.csv("employees.csv", rows,
                column("Employee Code", "employeeCode"),
                column("Full Name", "fullName"),
                column("Work Email", "workEmail"),
                column("Mobile", "mobile"),
                column("Employment Type", "employmentType"),
                column("Employment Status", "employmentStatus"),
                column("Department ID", "departmentId"),
                column("Designation ID", "designationId"),
                column("Location ID", "locationId"),
                column("Team ID", "teamId"),
                column("Reporting Manager ID", "reportingManagerId"),
                column("Joining Date", "joiningDate"),
                column("Confirmation Date", "confirmationDate"),
                column("PAN Number", "panNumber"),
                column("Aadhaar Number", "aadhaarNumber"),
                column("Bank Account Number", "bankAccountNumber"),
                column("Bank IFSC", "bankIfsc"));
    }

    private Specification<Employee> scopedSpec(String search, Map<String, String> filters, Boolean activeOnly,
                                               String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<Employee> spec = SpecificationBuilder.build(Employee.class, search, filters,
                activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(SCOPE_PERMISSION);
        if (allowed == null) {
            return spec;
        }
        Set<Long> scoped = new HashSet<>(allowed);
        Long ownId = currentPrincipal().getEmployeeId();
        if (ownId != null) {
            scoped.add(ownId);
        }
        if (scoped.isEmpty()) {
            return spec.and((root, query, cb) -> cb.disjunction());
        }
        Set<Long> finalScope = scoped;
        return spec.and((root, query, cb) -> root.get("id").in(finalScope));
    }

    private static Map<String, String> sanitizeFilters(Map<String, String> filters, boolean canViewSensitive) {
        if (filters == null) {
            return Map.of();
        }
        Map<String, String> safe = new HashMap<>(filters);
        if (!canViewSensitive) {
            SENSITIVE_FIELDS.forEach(field -> {
                safe.remove(field);
                safe.remove(field + "~");
            });
        }
        return safe;
    }

    private static Pageable pageable(int page, int size, String sortBy, String sortDir) {
        String safeSort = sortBy != null && !sortBy.isBlank() ? sortBy : "id";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(direction, safeSort));
    }

    private Map<String, Object> toView(Employee employee, boolean canViewSensitive) {
        Map<String, Object> view = fieldsOf(employee);
        if (!canViewSensitive) {
            MASKED_FIELDS.forEach(field -> {
                Object value = view.get(field);
                if (value != null && !String.valueOf(value).isBlank()) {
                    view.put(field, mask(String.valueOf(value)));
                }
            });
        }
        return view;
    }

    private static String mask(String value) {
        int length = value.length();
        return "****" + (length <= 4 ? value : value.substring(length - 4));
    }

    private boolean hasSensitiveData(Employee employee) {
        return employee.getPanNumber() != null || employee.getAadhaarNumber() != null
                || employee.getBankAccountNumber() != null || employee.getBankIfsc() != null;
    }

    private static Map<String, Object> project(Map<String, Object> source, Set<String> fields) {
        Map<String, Object> result = new LinkedHashMap<>();
        fields.forEach(field -> result.put(field, source.get(field)));
        return result;
    }

    private void validateRequired(Employee entity) {
        if (entity.getEmployeeCode() == null || entity.getEmployeeCode().isBlank()) {
            throw new BusinessException("Employee code is required");
        }
        if (entity.getFirstName() == null || entity.getFirstName().isBlank()) {
            throw new BusinessException("First name is required");
        }
        if (entity.getLastName() == null || entity.getLastName().isBlank()) {
            throw new BusinessException("Last name is required");
        }
        if (entity.getWorkEmail() == null || entity.getWorkEmail().isBlank()) {
            throw new BusinessException("Work email is required");
        }
        if (entity.getJoiningDate() == null) {
            throw new BusinessException("Joining date is required");
        }
    }

    private void ensureUniqueCode(Long id, String code) {
        if (code == null || code.isBlank()) {
            return;
        }
        Optional<Employee> existing = employeeRepository.findByEmployeeCode(code.trim());
        if (existing.isPresent() && !existing.get().getId().equals(id)) {
            throw new BusinessException("Employee code already exists: " + code);
        }
    }

    private void ensureUniqueEmail(Long id, String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<Employee> existing = employeeRepository.findByWorkEmailIgnoreCase(email.trim());
        if (existing.isPresent() && !existing.get().getId().equals(id)) {
            throw new BusinessException("Work email already exists: " + email);
        }
    }

    private static void deriveFullName(Employee entity) {
        if (entity.getFullName() == null || entity.getFullName().isBlank()) {
            entity.setFullName(joinName(entity.getFirstName(), entity.getLastName()));
        }
    }

    private static String joinName(String first, String last) {
        StringBuilder name = new StringBuilder();
        if (first != null && !first.isBlank()) name.append(first.trim());
        if (last != null && !last.isBlank()) {
            if (!name.isEmpty()) name.append(' ');
            name.append(last.trim());
        }
        return name.toString();
    }

    private List<String> submittedSensitiveFields(Employee existing, Employee patch) {
        return SENSITIVE_FIELDS.stream()
                .filter(field -> stringValue(readField(patch, field)) != null)
                .filter(field -> !Objects.equals(readField(existing, field), readField(patch, field)))
                .toList();
    }

    private void recordChanges(Long employeeId, Map<String, Object> before, Map<String, Object> after, String reason) {
        List<EmployeeChangeHistory> history = new ArrayList<>();
        for (String field : AUDITED_FIELDS) {
            Object oldValue = before == null ? null : before.get(field);
            Object newValue = after.get(field);
            if (Objects.equals(stringValue(oldValue), stringValue(newValue))) {
                continue;
            }
            EmployeeChangeHistory entry = new EmployeeChangeHistory();
            entry.setEmployeeId(employeeId);
            entry.setFieldName(field);
            entry.setOldValue(truncateHistory(sensitiveValue(field, oldValue)));
            entry.setNewValue(truncateHistory(sensitiveValue(field, newValue)));
            entry.setReason(reason);
            history.add(entry);
        }
        if (!history.isEmpty()) {
            changeHistoryRepository.saveAll(history);
            auditService.logCurrent("FIELD_CHANGE", "EMPLOYEE", employeeId,
                    "Recorded " + history.size() + " field change(s): "
                            + history.stream().map(EmployeeChangeHistory::getFieldName)
                            .collect(java.util.stream.Collectors.joining(", ")));
        }
    }

    private static String sensitiveValue(String field, Object value) {
        String text = stringValue(value);
        return text != null && SENSITIVE_FIELDS.contains(field) ? mask(text) : text;
    }

    private static String truncateHistory(String value) {
        return value != null && value.length() > 500 ? value.substring(0, 500) : value;
    }

    private void recordEmploymentChange(Long employeeId, Map<String, Object> before, Map<String, Object> after) {
        if (EMPLOYMENT_FIELDS.stream().noneMatch(field -> !Objects.equals(before.get(field), after.get(field)))) {
            return;
        }
        String changeType;
        if (!Objects.equals(before.get("departmentId"), after.get("departmentId"))
                || !Objects.equals(before.get("locationId"), after.get("locationId"))
                || !Objects.equals(before.get("teamId"), after.get("teamId"))) {
            changeType = "TRANSFER";
        } else if (!Objects.equals(before.get("designationId"), after.get("designationId"))) {
            changeType = "DESIGNATION_CHANGE";
        } else if (!Objects.equals(before.get("reportingManagerId"), after.get("reportingManagerId"))) {
            changeType = "MANAGER_CHANGE";
        } else if (!Objects.equals(before.get("employmentStatus"), after.get("employmentStatus"))) {
            changeType = "STATUS_CHANGE";
        } else {
            changeType = "UPDATE";
        }
        createEmploymentRecord(employeeId, changeType, LocalDate.now(), before, after,
                "Employment details updated: " + changeType);
    }

    private void createEmploymentRecord(Long employeeId, String changeType, LocalDate effectiveDate,
                                        Map<String, Object> before, Map<String, Object> after, String remarks) {
        EmploymentRecord record = new EmploymentRecord();
        record.setEmployeeId(employeeId);
        record.setChangeType(changeType);
        record.setEffectiveDate(effectiveDate != null ? effectiveDate : LocalDate.now());
        record.setToDepartmentId(asLong(after.get("departmentId")));
        record.setToDesignationId(asLong(after.get("designationId")));
        record.setFromManagerId(before == null ? null : asLong(before.get("reportingManagerId")));
        record.setToManagerId(asLong(after.get("reportingManagerId")));
        record.setFromStatus(before == null ? null : stringValue(before.get("employmentStatus")));
        record.setToStatus(stringValue(after.get("employmentStatus")));
        if (before != null) {
            record.setFromDepartmentId(asLong(before.get("departmentId")));
            record.setFromDesignationId(asLong(before.get("designationId")));
        }
        record.setRemarks(remarks);
        EmploymentRecord saved = employmentRecordRepository.save(record);
        auditService.logCurrent("CREATE", "EMPLOYMENT_RECORD", saved.getId(),
                "Created " + changeType + " employment record for employee #" + employeeId);
    }

    private Map<String, Object> normalizeRow(Map<String, Object> row) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            String clean = key == null ? "" : key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (!clean.isBlank() && !IMMUTABLE_IMPORT_FIELDS.contains(clean)) {
                normalized.put(clean, value);
            }
        });
        return normalized;
    }

    private static void setField(Object target, String fieldName, Object value) {
        Field field = fieldOf(target.getClass(), fieldName);
        if (field == null || value == null) {
            return;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return;
        }
        try {
            field.setAccessible(true);
            Class<?> type = field.getType();
            if (type == String.class) {
                field.set(target, text);
            } else if (type == Long.class || type == long.class) {
                field.set(target, Long.valueOf(text));
            } else if (type == Integer.class || type == int.class) {
                field.set(target, Integer.valueOf(text));
            } else if (type == LocalDate.class) {
                field.set(target, LocalDate.parse(text));
            } else if (type == Boolean.class || type == boolean.class) {
                field.set(target, Boolean.valueOf(text));
            } else {
                throw new BusinessException("Unsupported field type for " + field.getName());
            }
        } catch (NumberFormatException | java.time.format.DateTimeParseException ex) {
            throw new BusinessException("Invalid value for " + field.getName() + ": " + text);
        } catch (IllegalAccessException ex) {
            throw new BusinessException("Unable to set field: " + field.getName());
        }
    }

    private static Field fieldOf(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (!field.isSynthetic() && !Modifier.isStatic(field.getModifiers())
                        && normalizeFieldName(field.getName()).equals(name)) {
                    return field;
                }
            }
            current = current.getSuperclass();
        }
        return null;
    }

    private static String normalizeFieldName(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static Map<String, Object> fieldsOf(Object entity) {
        Map<String, Object> fields = new LinkedHashMap<>();
        Class<?> current = entity.getClass();
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    fields.put(field.getName(), field.get(entity));
                } catch (IllegalAccessException ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return fields;
    }

    private static Object readField(Object entity, String name) {
        Field field = fieldOf(entity.getClass(), normalizeFieldName(name));
        if (field == null) {
            return null;
        }
        try {
            field.setAccessible(true);
            return field.get(entity);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof String text ? text : String.valueOf(value);
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Long number) {
            return number;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Map.Entry<String, Function<Object, Object>> column(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }

    private static UserPrincipal currentPrincipal() {
        return UserDetailsServiceImpl.current();
    }

    private static boolean isOwn(UserPrincipal principal, Long employeeId) {
        return employeeId != null && employeeId.equals(principal.getEmployeeId());
    }
}
