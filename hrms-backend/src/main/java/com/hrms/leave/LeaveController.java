package com.hrms.leave;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/leave")
public class LeaveController {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final LeaveRequestService leaveRequestService;
    private final LeaveBalanceService leaveBalanceService;

    public LeaveController(LeaveRequestService leaveRequestService, LeaveBalanceService leaveBalanceService) {
        this.leaveRequestService = leaveRequestService;
        this.leaveBalanceService = leaveBalanceService;
    }

    @GetMapping("/balances")
    @RequirePermission("LEAVE.VIEW.OWN")
    public ApiResponse<List<Map<String, Object>>> balances(@RequestParam(required = false) Long employeeId,
                                                           @RequestParam(required = false) Integer year) {
        return ApiResponse.ok(leaveRequestService.getBalance(employeeId,
                year != null ? year : Year.now().getValue()));
    }

    @PostMapping("/balances/adjust")
    @RequirePermission("LEAVE.POLICY.MANAGE")
    public ApiResponse<LeaveBalance> adjustBalance(@Valid @RequestBody AdjustBalanceRequest request) {
        return ApiResponse.ok("Leave balance adjusted", leaveBalanceService.adjustBalance(
                request.getEmployeeId(), request.getLeaveTypeId(), request.getYear(),
                request.getDays(), request.getRemarks()));
    }

    @GetMapping("/requests")
    @RequirePermission("LEAVE.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> requests(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(leaveRequestService.listRequests(
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/requests/{id}")
    @RequirePermission("LEAVE.VIEW.OWN")
    public ApiResponse<Map<String, Object>> request(@PathVariable Long id) {
        LeaveRequest request = leaveRequestService.get(id);
        leaveRequestService.verifyOwnOrScope(request.getEmployeeId());
        return ApiResponse.ok(LeaveRequestService.toView(request));
    }

    @PostMapping("/requests")
    @RequirePermission("LEAVE.APPLY")
    public ApiResponse<LeaveRequest> apply(@Valid @RequestBody LeaveRequestService.ApplyRequest request) {
        return ApiResponse.ok("Leave request submitted", leaveRequestService.apply(request));
    }

    @PostMapping("/requests/{id}/decide")
    @RequirePermission("LEAVE.APPROVE.REPORTING_LINE")
    public ApiResponse<LeaveRequest> decide(@PathVariable Long id,
                                            @Valid @RequestBody DecideRequest request) {
        return ApiResponse.ok("Decision recorded",
                leaveRequestService.decide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/requests/{id}/cancel")
    @RequirePermission("LEAVE.APPLY")
    public ApiResponse<LeaveRequest> cancel(@PathVariable Long id) {
        return ApiResponse.ok("Leave request cancelled", leaveRequestService.cancel(id));
    }

    @GetMapping("/approval-queue")
    @RequirePermission("LEAVE.APPROVE.REPORTING_LINE")
    public ApiResponse<List<Map<String, Object>>> approvalQueue() {
        return ApiResponse.ok(leaveRequestService.approvalQueue());
    }

    @GetMapping("/team-calendar")
    @RequirePermission("LEAVE.VIEW.DEPARTMENT")
    public ApiResponse<List<Map<String, Object>>> teamCalendar(@RequestParam(required = false) LocalDate from,
                                                               @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(leaveRequestService.teamCalendar(from, to));
    }

    @GetMapping("/reports")
    @RequirePermission("LEAVE.REPORT.VIEW")
    public ApiResponse<List<Map<String, Object>>> reports(@RequestParam(required = false) LocalDate from,
                                                          @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(leaveRequestService.reports(from, to));
    }

    @GetMapping("/export")
    @RequirePermission("LEAVE.REPORT.VIEW")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        return leaveRequestService.exportCsv(from, to);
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

    @Getter
    @Setter
    public static class AdjustBalanceRequest {
        @NotNull(message = "employeeId is required")
        private Long employeeId;
        @NotNull(message = "leaveTypeId is required")
        private Long leaveTypeId;
        @NotNull(message = "year is required")
        private Integer year;
        @NotNull(message = "days is required")
        private BigDecimal days;
        private String remarks;
    }

    @Getter
    @Setter
    public static class DecideRequest {
        @NotNull(message = "decision is required")
        private String decision;
        private String comments;
    }
}
