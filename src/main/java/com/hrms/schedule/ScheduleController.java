package com.hrms.schedule;

import com.hrms.common.ApiResponse;
import com.hrms.common.CsvExporter;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.RequirePermission;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/schedule")
public class ScheduleController {

    private final WorkScheduleRepository workScheduleRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftRepository shiftRepository;
    private final DataScopeHelper dataScopeHelper;

    public ScheduleController(WorkScheduleRepository workScheduleRepository,
                              ShiftAssignmentRepository shiftAssignmentRepository,
                              ShiftRepository shiftRepository,
                              DataScopeHelper dataScopeHelper) {
        this.workScheduleRepository = workScheduleRepository;
        this.shiftAssignmentRepository = shiftAssignmentRepository;
        this.shiftRepository = shiftRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @GetMapping("/calendar")
    @RequirePermission("SCHEDULE.VIEW.TEAM")
    public ApiResponse<List<Map<String, Object>>> calendar(@RequestParam(required = false) LocalDate from,
                                                           @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(buildCalendar(from, to, "SCHEDULE.VIEW.TEAM"));
    }

    @GetMapping("/reports")
    @RequirePermission("SCHEDULE.REPORT.VIEW")
    public ApiResponse<List<Map<String, Object>>> reports(@RequestParam(required = false) LocalDate from,
                                                          @RequestParam(required = false) LocalDate to) {
        YearMonth current = YearMonth.now();
        LocalDate start = from != null ? from : current.atDay(1);
        LocalDate end = to != null ? to : current.atEndOfMonth();
        Set<Long> allowed = scopedIds("SCHEDULE.REPORT.VIEW");
        Map<Long, Shift> shifts = shiftRepository.findAll().stream()
                .collect(Collectors.toMap(Shift::getId, shift -> shift));
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (WorkSchedule schedule : workScheduleRepository.findAll()) {
            if (!inScope(schedule.getEmployeeId(), allowed) || !overlaps(schedule, start, end)) continue;
            Shift shift = shifts.get(schedule.getShiftId());
            Map<String, Object> row = grouped.computeIfAbsent(key(schedule.getEmployeeId(), schedule.getShiftId()),
                    k -> newRow(schedule.getEmployeeId(), shift));
            row.put("scheduleCount", (Integer) row.get("scheduleCount") + 1);
            row.put("pattern", schedule.getPattern());
            row.put("weeklyOffDays", schedule.getWeeklyOffDays());
        }
        for (ShiftAssignment assignment : shiftAssignmentRepository.findAll()) {
            if (!inScope(assignment.getEmployeeId(), allowed)) continue;
            if (assignment.getEffectiveDate().isAfter(end)) continue;
            if (assignment.getEndDate() != null && assignment.getEndDate().isBefore(start)) continue;
            Shift shift = shifts.get(assignment.getShiftId());
            Map<String, Object> row = grouped.computeIfAbsent(key(assignment.getEmployeeId(), assignment.getShiftId()),
                    k -> newRow(assignment.getEmployeeId(), shift));
            row.put("assignmentCount", (Integer) row.get("assignmentCount") + 1);
            BigDecimal workingHours = shift == null ? null : shift.getWorkingHours();
            if (workingHours != null) {
                row.put("totalWorkingHours", ((BigDecimal) row.get("totalWorkingHours")).add(workingHours));
            }
        }
        return ApiResponse.ok(new ArrayList<>(grouped.values()));
    }

    @GetMapping("/export")
    @RequirePermission("SCHEDULE.REPORT.VIEW")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        List<Map<String, Object>> rows = buildCalendar(from, to, "SCHEDULE.REPORT.VIEW");
        return CsvExporter.csv("work-schedule-calendar.csv", rows,
                column("Employee ID", "employeeId"),
                column("Shift Code", "shiftCode"),
                column("Shift Name", "shiftName"),
                column("Start Time", "startTime"),
                column("End Time", "endTime"),
                column("Working Hours", "workingHours"),
                column("Night Shift", "isNightShift"),
                column("Effective From", "effectiveFrom"),
                column("Effective To", "effectiveTo"),
                column("Pattern", "pattern"),
                column("Weekly Off Days", "weeklyOffDays"),
                column("Location ID", "locationId"));
    }

    private List<Map<String, Object>> buildCalendar(LocalDate from, LocalDate to, String permission) {
        YearMonth current = YearMonth.now();
        LocalDate start = from != null ? from : current.atDay(1);
        LocalDate end = to != null ? to : current.atEndOfMonth();
        Set<Long> allowed = scopedIds(permission);
        Map<Long, Shift> shifts = shiftRepository.findAll().stream()
                .collect(Collectors.toMap(Shift::getId, shift -> shift));
        return workScheduleRepository.findAll().stream()
                .filter(schedule -> inScope(schedule.getEmployeeId(), allowed))
                .filter(schedule -> overlaps(schedule, start, end))
                .sorted(Comparator.comparing(WorkSchedule::getEffectiveFrom)
                        .thenComparing(WorkSchedule::getEmployeeId))
                .map(schedule -> {
                    Shift shift = shifts.get(schedule.getShiftId());
                    Map<String, Object> row = ScheduleViews.toView(schedule);
                    row.put("shiftCode", shift == null ? null : shift.getCode());
                    row.put("shiftName", shift == null ? null : shift.getName());
                    row.put("startTime", shift == null ? null : shift.getStartTime());
                    row.put("endTime", shift == null ? null : shift.getEndTime());
                    row.put("workingHours", shift == null ? null : shift.getWorkingHours());
                    row.put("isNightShift", shift != null && shift.isNightShift());
                    return row;
                })
                .toList();
    }

    private Set<Long> scopedIds(String permission) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(permission);
        if (allowed == null) return null;
        Set<Long> scoped = new HashSet<>(allowed);
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        if (ownId != null) scoped.add(ownId);
        return scoped;
    }

    private static boolean inScope(Long employeeId, Set<Long> allowed) {
        return allowed == null || allowed.contains(employeeId);
    }

    private static boolean overlaps(WorkSchedule schedule, LocalDate start, LocalDate end) {
        if (schedule.getEffectiveFrom().isAfter(end)) return false;
        return schedule.getEffectiveTo() == null || !schedule.getEffectiveTo().isBefore(start);
    }

    private static String key(Long employeeId, Long shiftId) {
        return employeeId + ":" + shiftId;
    }

    private static Map<String, Object> newRow(Long employeeId, Shift shift) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("employeeId", employeeId);
        row.put("shiftId", shift == null ? null : shift.getId());
        row.put("shiftCode", shift == null ? null : shift.getCode());
        row.put("shiftName", shift == null ? null : shift.getName());
        row.put("startTime", shift == null ? null : shift.getStartTime());
        row.put("endTime", shift == null ? null : shift.getEndTime());
        row.put("isNightShift", shift != null && shift.isNightShift());
        row.put("scheduleCount", 0);
        row.put("assignmentCount", 0);
        row.put("totalWorkingHours", BigDecimal.ZERO);
        return row;
    }

    private static Map.Entry<String, Function<Object, Object>> column(String header, String key) {
        return Map.entry(header, row -> ((Map<?, ?>) row).get(key));
    }
}
