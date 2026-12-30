package com.hrms.attendance;

import com.hrms.common.*;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;

@Service
public class AttendanceRecordService extends CrudService<AttendanceRecord> {

    public static final String VIEW_OWN = "ATTENDANCE.VIEW.OWN";
    public static final String VIEW_TEAM = "ATTENDANCE.VIEW.TEAM";
    public static final String MANAGE = "ATTENDANCE.MANAGE";

    private static final Set<String> VALID_STATUSES = Set.of(
            "PRESENT", "ABSENT", "LATE", "HALF_DAY", "ON_LEAVE", "WORK_FROM_HOME", "HOLIDAY", "WEEK_OFF");
    private static final Set<String> IMMUTABLE_IMPORT_FIELDS = Set.of(
            "id", "createdat", "updatedat", "createdby", "updatedby", "active");

    private final AttendanceRecordRepository attendanceRecordRepository;
    private final RegularizationRequestRepository regularizationRequestRepository;
    private final AttendancePolicyRepository attendancePolicyRepository;
    private final DataScopeHelper dataScopeHelper;

    public AttendanceRecordService(AttendanceRecordRepository attendanceRecordRepository,
                                   RegularizationRequestRepository regularizationRequestRepository,
                                   AttendancePolicyRepository attendancePolicyRepository,
                                   DataScopeHelper dataScopeHelper) {
        super(attendanceRecordRepository, AttendanceRecord.class, "AttendanceRecord");
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.regularizationRequestRepository = regularizationRequestRepository;
        this.attendancePolicyRepository = attendancePolicyRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Override
    @Transactional
    public AttendanceRecord create(AttendanceRecord entity) {
        return recordAttendance(entity);
    }

    @Override
    @Transactional
    public AttendanceRecord update(Long id, AttendanceRecord patch) {
        AttendanceRecord existing = get(id);
        copyNonNull(patch, existing);
        return recordAttendance(existing);
    }

    @Transactional
    public AttendanceRecord recordAttendance(AttendanceRecord input) {
        if (input == null || input.getEmployeeId() == null) {
            throw new BusinessException("employeeId is required");
        }
        if (input.getAttendanceDate() == null) {
            throw new BusinessException("attendanceDate is required");
        }
        AttendancePolicy policy = activePolicy();
        AttendanceRecord existing = attendanceRecordRepository
                .findByEmployeeIdAndAttendanceDate(input.getEmployeeId(), input.getAttendanceDate())
                .orElse(null);
        AttendanceRecord target = existing == null ? new AttendanceRecord() : existing;
        copyNonNull(input, target);
        target.setEmployeeId(input.getEmployeeId());
        target.setAttendanceDate(input.getAttendanceDate());
        if (existing == null) {
            if (target.getStatus() == null) target.setStatus("PRESENT");
            if (target.getSource() == null) target.setSource("MANUAL");
        }
        validateStatus(target.getStatus());
        applyWorkMetrics(target, policy);
        if (existing != null) {
            AttendanceRecord saved = attendanceRecordRepository.save(target);
            auditService.logUpdate(saved, entityType);
            return saved;
        }
        return super.create(target);
    }

    @Transactional
    public Map<String, Object> bulkImport(List<Map<String, Object>> rows) {
        if (rows == null) {
            throw new BusinessException("Import rows are required");
        }
        int created = 0;
        int updated = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Long employeeId = null;
            try {
                Map<String, Object> row = rows.get(i);
                if (row == null || row.isEmpty()) {
                    throw new BusinessException("Row is empty");
                }
                Map<String, Object> normalized = normalizeRow(row);
                employeeId = asLong(normalized.get("employeeid"));
                AttendanceRecord record = new AttendanceRecord();
                normalized.forEach((key, value) -> setField(record, key, value));
                boolean exists = employeeId != null && record.getAttendanceDate() != null
                        && attendanceRecordRepository
                        .findByEmployeeIdAndAttendanceDate(employeeId, record.getAttendanceDate()).isPresent();
                recordAttendance(record);
                if (exists) updated++;
                else created++;
            } catch (Exception ex) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("row", i);
                error.put("employeeId", employeeId);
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
    public Map<String, Object> monthlySummary(Long employeeId, int year, int month) {
        if (year < 1900 || year > 2100 || month < 1 || month > 12) {
            throw new BusinessException("Invalid year or month");
        }
        Long targetEmployeeId = employeeId != null ? employeeId : UserDetailsServiceImpl.current().getEmployeeId();
        if (targetEmployeeId == null) {
            throw new BusinessException("employeeId is required");
        }
        verifyScope(VIEW_OWN, targetEmployeeId);
        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();
        List<AttendanceRecord> records = attendanceRecordRepository
                .findByEmployeeIdAndAttendanceDateBetween(targetEmployeeId, from, to);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("employeeId", targetEmployeeId);
        summary.put("year", year);
        summary.put("month", month);
        summary.put("presentDays", countStatus(records, "PRESENT"));
        summary.put("absentDays", countStatus(records, "ABSENT"));
        summary.put("lateDays", countStatus(records, "LATE"));
        summary.put("leaveDays", countStatus(records, "ON_LEAVE"));
        summary.put("halfDays", countStatus(records, "HALF_DAY"));
        summary.put("workFromHomeDays", countStatus(records, "WORK_FROM_HOME"));
        summary.put("holidayDays", countStatus(records, "HOLIDAY"));
        summary.put("weekOffDays", countStatus(records, "WEEK_OFF"));
        summary.put("totalWorkHours", records.stream()
                .map(AttendanceRecord::getWorkHours)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP));
        summary.put("records", records.stream().map(AttendanceRecordService::toView).toList());
        return summary;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboardSummary() {
        LocalDate today = LocalDate.now();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(VIEW_TEAM);
        List<AttendanceRecord> records = attendanceRecordRepository.findByAttendanceDate(today).stream()
                .filter(record -> allowed == null || allowed.contains(record.getEmployeeId()))
                .toList();
        long regularizationPending = regularizationRequestRepository.findByStatus("PENDING").stream()
                .filter(request -> allowed == null || allowed.contains(request.getEmployeeId()))
                .count();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("date", today);
        summary.put("present", countStatus(records, "PRESENT") + countStatus(records, "WORK_FROM_HOME"));
        summary.put("late", countStatus(records, "LATE"));
        summary.put("absent", countStatus(records, "ABSENT"));
        summary.put("onLeave", countStatus(records, "ON_LEAVE"));
        summary.put("halfDay", countStatus(records, "HALF_DAY"));
        summary.put("holiday", countStatus(records, "HOLIDAY"));
        summary.put("weekOff", countStatus(records, "WEEK_OFF"));
        summary.put("regularizationPending", regularizationPending);
        summary.put("totalRecords", records.size());
        summary.put("scopedEmployees", allowed == null ? null : allowed.size());
        return summary;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listView(String scopePermission, String search,
                                                      Map<String, String> filters, Boolean activeOnly,
                                                      String dateField, LocalDate fromDate, LocalDate toDate,
                                                      int page, int size, String sortBy, String sortDir) {
        Specification<AttendanceRecord> spec = scopedSpec(scopePermission, search, filters, activeOnly,
                dateField, fromDate, toDate);
        Page<AttendanceRecord> result = attendanceRecordRepository.findAll(spec, pageable(page, size, sortBy, sortDir));
        List<Map<String, Object>> views = result.getContent().stream()
                .map(AttendanceRecordService::toView).toList();
        return new PageResponse<>(views, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> lateArrivals(String scopePermission, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate start = from != null ? from : today;
        LocalDate end = to != null ? to : today;
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(scopePermission);
        return attendanceRecordRepository.findByAttendanceDateBetween(start, end).stream()
                .filter(record -> allowed == null || allowed.contains(record.getEmployeeId()))
                .filter(record -> "LATE".equalsIgnoreCase(record.getStatus()) || record.getLateMinutes() > 0)
                .sorted(Comparator.comparing(AttendanceRecord::getAttendanceDate).reversed()
                        .thenComparing(AttendanceRecord::getEmployeeId))
                .map(AttendanceRecordService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportCsv(String scopePermission, String search,
                                            Map<String, String> filters, Boolean activeOnly,
                                            String dateField, LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> rows = attendanceRecordRepository
                .findAll(scopedSpec(scopePermission, search, filters, activeOnly, dateField, fromDate, toDate),
                        Sort.by(Sort.Direction.ASC, "attendanceDate", "employeeId"))
                .stream().map(AttendanceRecordService::toView).toList();
        return CsvExporter.csv("attendance-records.csv", rows,
                column("Employee ID", "employeeId"),
                column("Attendance Date", "attendanceDate"),
                column("Check In", "checkIn"),
                column("Check Out", "checkOut"),
                column("Status", "status"),
                column("Work Hours", "workHours"),
                column("Late Minutes", "lateMinutes"),
                column("Early Departure Minutes", "earlyDepartureMinutes"),
                column("Source", "source"),
                column("Remarks", "remarks"));
    }

    public void verifyScope(String permission, Long employeeId) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (employeeId != null && employeeId.equals(principal.getEmployeeId())) {
            return;
        }
        dataScopeHelper.verifyEmployeeAccess(permission, employeeId);
    }

    @Transactional(readOnly = true)
    public AttendancePolicy activePolicy() {
        return attendancePolicyRepository.findFirstByActiveTrueOrderByIdAsc().orElse(null);
    }

    public static void applyWorkMetrics(AttendanceRecord record, AttendancePolicy policy) {
        if (record.getCheckIn() == null || record.getCheckOut() == null
                || !record.getCheckOut().isAfter(record.getCheckIn())) {
            if (record.getCheckIn() != null && record.getCheckOut() != null) {
                record.setWorkHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
            return;
        }
        long minutes = ChronoUnit.MINUTES.between(record.getCheckIn(), record.getCheckOut());
        record.setWorkHours(BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        int late = 0;
        int early = 0;
        if (policy != null) {
            try {
                LocalTime shiftStart = LocalTime.parse(policy.getShiftStartTime());
                LocalTime shiftEnd = LocalTime.parse(policy.getShiftEndTime());
                LocalTime graceEnd = shiftStart.plusMinutes(Math.max(0, policy.getGraceMinutes()));
                LocalTime actualIn = record.getCheckIn().toLocalTime();
                LocalTime actualOut = record.getCheckOut().toLocalTime();
                if (actualIn.isAfter(graceEnd)) {
                    late = (int) ChronoUnit.MINUTES.between(graceEnd, actualIn);
                }
                if (actualOut.isBefore(shiftEnd)) {
                    early = (int) ChronoUnit.MINUTES.between(actualOut, shiftEnd);
                }
            } catch (DateTimeParseException | ArithmeticException ignored) {
            }
        }
        record.setLateMinutes(late);
        record.setEarlyDepartureMinutes(early);
        if (record.getStatus() == null || "PRESENT".equalsIgnoreCase(record.getStatus())) {
            if (late > 0) {
                record.setStatus("LATE");
            }
            if (policy != null && policy.getMinWorkHours() != null
                    && record.getWorkHours().compareTo(policy.getMinWorkHours()) < 0) {
                record.setStatus("HALF_DAY");
            }
        }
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

    private Specification<AttendanceRecord> scopedSpec(String scopePermission, String search,
                                                       Map<String, String> filters, Boolean activeOnly,
                                                       String dateField, LocalDate fromDate, LocalDate toDate) {
        Specification<AttendanceRecord> spec = SpecificationBuilder.build(AttendanceRecord.class, search,
                filters, activeOnly, dateField, fromDate, toDate);
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(scopePermission);
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        if (allowed == null) {
            return spec;
        }
        Set<Long> scoped = new HashSet<>(allowed);
        if (ownId != null) scoped.add(ownId);
        if (scoped.isEmpty()) {
            return spec.and((root, query, cb) -> cb.disjunction());
        }
        Set<Long> finalScope = scoped;
        return spec.and((root, query, cb) -> root.get("employeeId").in(finalScope));
    }

    private static Pageable pageable(int page, int size, String sortBy, String sortDir) {
        String safeSort = sortBy != null && !sortBy.isBlank() ? sortBy : "attendanceDate";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(direction, safeSort));
    }

    private static long countStatus(List<AttendanceRecord> records, String status) {
        return records.stream().filter(record -> status.equalsIgnoreCase(record.getStatus())).count();
    }

    private static void validateStatus(String status) {
        if (status == null || !VALID_STATUSES.contains(status.toUpperCase(Locale.ROOT))) {
            throw new BusinessException("Invalid attendance status: " + status);
        }
    }

    private static Map<String, Object> normalizeRow(Map<String, Object> row) {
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
        if (field == null || value == null) return;
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return;
        try {
            field.setAccessible(true);
            Class<?> type = field.getType();
            if (type == String.class) {
                field.set(target, text);
            } else if (type == Long.class || type == long.class) {
                field.set(target, Long.valueOf(text));
            } else if (type == Integer.class || type == int.class) {
                field.set(target, Integer.valueOf(text));
            } else if (type == BigDecimal.class) {
                field.set(target, new BigDecimal(text));
            } else if (type == LocalDate.class) {
                field.set(target, LocalDate.parse(text));
            } else if (type == LocalDateTime.class) {
                field.set(target, text.contains("T")
                        ? LocalDateTime.parse(text)
                        : LocalDateTime.parse(text.replace(' ', 'T')));
            } else {
                throw new BusinessException("Unsupported field type for " + field.getName());
            }
        } catch (NumberFormatException | DateTimeParseException ex) {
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

    private static Long asLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long number) return number;
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Map.Entry<String, Function<Object, Object>> column(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }
}
