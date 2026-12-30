package com.hrms.attendance;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/attendance/regularization")
public class RegularizationController {

    private final RegularizationRequestService regularizationRequestService;

    public RegularizationController(RegularizationRequestService regularizationRequestService) {
        this.regularizationRequestService = regularizationRequestService;
    }

    @GetMapping
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir) {
        Map<String, String> filters = new java.util.HashMap<>();
        if (status != null && !status.isBlank()) filters.put("status", status);
        if (employeeId != null) filters.put("employeeId", String.valueOf(employeeId));
        return ApiResponse.ok(regularizationRequestService.listView(search, filters, null, null,
                null, null, page, size, sortBy, sortDir));
    }

    @GetMapping("/queue")
    @RequirePermission("ATTENDANCE.REGULARIZE.REPORTING_LINE")
    public ApiResponse<List<Map<String, Object>>> queue() {
        return ApiResponse.ok(regularizationRequestService.queue());
    }

    @GetMapping("/{id}")
    @RequirePermission("ATTENDANCE.VIEW.OWN")
    public ApiResponse<RegularizationRequest> get(@PathVariable Long id) {
        return ApiResponse.ok(regularizationRequestService.getForCurrentUser(id));
    }

    @PostMapping
    @RequirePermission("ATTENDANCE.REGULARIZE.OWN")
    public ApiResponse<RegularizationRequest> submit(@Valid @RequestBody SubmitRequest request) {
        return ApiResponse.ok("Regularization request submitted", regularizationRequestService.submit(
                request.getEmployeeId(), request.getAttendanceDate(),
                request.getCheckIn(), request.getCheckOut(), request.getReason()));
    }

    @PostMapping("/{id}/decide")
    @RequirePermission("ATTENDANCE.REGULARIZE.REPORTING_LINE")
    public ApiResponse<RegularizationRequest> decide(@PathVariable Long id,
                                                     @Valid @RequestBody DecideRequest request) {
        return ApiResponse.ok("Decision recorded",
                regularizationRequestService.decide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission("ATTENDANCE.REGULARIZE.OWN")
    public ApiResponse<RegularizationRequest> cancel(@PathVariable Long id) {
        return ApiResponse.ok("Regularization request cancelled", regularizationRequestService.cancel(id));
    }

    @Getter
    @Setter
    public static class SubmitRequest {
        private Long employeeId;
        @NotNull(message = "attendanceDate is required")
        private LocalDate attendanceDate;
        private LocalDateTime checkIn;
        private LocalDateTime checkOut;
        @NotNull(message = "reason is required")
        private String reason;
    }

    @Getter
    @Setter
    public static class DecideRequest {
        @NotNull(message = "decision is required")
        private String decision;
        private String comments;
    }
}
