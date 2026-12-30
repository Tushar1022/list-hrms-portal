package com.hrms.attendance;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final AttendanceRecordService attendanceRecordService;

    public AttendanceController(AttendanceRecordService attendanceRecordService) {
        this.attendanceRecordService = attendanceRecordService;
    }

    @GetMapping("/dashboard")
    @RequirePermission("ATTENDANCE.VIEW.TEAM")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(attendanceRecordService.dashboardSummary());
    }

    @GetMapping("/records")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> records(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(attendanceRecordService.listView(AttendanceRecordService.VIEW_OWN,
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/records/{id}")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<Map<String, Object>> record(@PathVariable Long id) {
        AttendanceRecord record = attendanceRecordService.get(id);
        attendanceRecordService.verifyScope(AttendanceRecordService.VIEW_OWN, record.getEmployeeId());
        return ApiResponse.ok(AttendanceRecordService.toView(record));
    }

    @PostMapping("/records")
    @RequirePermission("ATTENDANCE.MANAGE")
    public ApiResponse<AttendanceRecord> recordAttendance(@RequestBody AttendanceRecord record) {
        return ApiResponse.ok("Attendance recorded", attendanceRecordService.recordAttendance(record));
    }

    @PostMapping("/import")
    @RequirePermission("ATTENDANCE.MANAGE")
    public ApiResponse<Map<String, Object>> bulkImport(@RequestBody List<Map<String, Object>> rows) {
        return ApiResponse.ok("Bulk import completed", attendanceRecordService.bulkImport(rows));
    }

    @GetMapping("/my-calendar")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<Map<String, Object>> myCalendar(@RequestParam(required = false) Integer year,
                                                       @RequestParam(required = false) Integer month) {
        YearMonth current = YearMonth.now();
        Long ownId = UserDetailsServiceImpl.current().getEmployeeId();
        return ApiResponse.ok(attendanceRecordService.monthlySummary(ownId,
                year != null ? year : current.getYear(), month != null ? month : current.getMonthValue()));
    }

    @GetMapping("/team")
    @RequirePermission("ATTENDANCE.VIEW.TEAM")
    public ApiResponse<PageResponse<Map<String, Object>>> team(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(attendanceRecordService.listView(AttendanceRecordService.VIEW_TEAM,
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/monthly-summary")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<Map<String, Object>> monthlySummary(@RequestParam(required = false) Long employeeId,
                                                           @RequestParam(required = false) Integer year,
                                                           @RequestParam(required = false) Integer month) {
        YearMonth current = YearMonth.now();
        return ApiResponse.ok(attendanceRecordService.monthlySummary(employeeId,
                year != null ? year : current.getYear(), month != null ? month : current.getMonthValue()));
    }

    @GetMapping("/late-arrivals")
    @RequirePermission("ATTENDANCE.VIEW.TEAM")
    public ApiResponse<List<Map<String, Object>>> lateArrivals(@RequestParam(required = false) LocalDate from,
                                                               @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(attendanceRecordService.lateArrivals(
                AttendanceRecordService.VIEW_TEAM, from, to));
    }

    @GetMapping("/export")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ResponseEntity<byte[]> export(@RequestParam MultiValueMap<String, String> params) {
        return attendanceRecordService.exportCsv(AttendanceRecordService.VIEW_OWN,
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")));
    }

    private static Map<String, String> filters(MultiValueMap<String, String> params) {
        Map<String, String> filters = new HashMap<>();
        params.forEach((key, values) -> {
            if (!RESERVED.contains(key) && values != null && !values.isEmpty()) {
                filters.put(key, values.get(0));
            }
        });
        return filters;
    }

    private static Boolean activeOnly(MultiValueMap<String, String> params) {
        return params.containsKey("activeOnly") ? Boolean.valueOf(params.getFirst("activeOnly")) : null;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDate.parse(value);
        } catch (Exception ex) {
            return null;
        }
    }
}
