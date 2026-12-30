package com.hrms.schedule;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/schedule/change-requests")
public class ShiftChangeRequestController {

    private final ShiftChangeRequestService shiftChangeRequestService;

    public ShiftChangeRequestController(ShiftChangeRequestService shiftChangeRequestService) {
        this.shiftChangeRequestService = shiftChangeRequestService;
    }

    @GetMapping
    @RequirePermission("SCHEDULE.VIEW.TEAM")
    public ApiResponse<PageResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir) {
        Map<String, String> filters = new HashMap<>();
        if (status != null && !status.isBlank()) filters.put("status", status);
        if (employeeId != null) filters.put("employeeId", String.valueOf(employeeId));
        return ApiResponse.ok(shiftChangeRequestService.listScoped(search, filters, null, null,
                null, null, page, size, sortBy, sortDir));
    }

    @GetMapping("/queue")
    @RequirePermission("SCHEDULE.APPROVE.REPORTING_LINE")
    public ApiResponse<List<Map<String, Object>>> queue() {
        return ApiResponse.ok(shiftChangeRequestService.queue());
    }

    @GetMapping("/{id}")
    @RequirePermission("SCHEDULE.VIEW.TEAM")
    public ApiResponse<ShiftChangeRequest> get(@PathVariable Long id) {
        return ApiResponse.ok(shiftChangeRequestService.getForCurrentUser(id));
    }

    @PostMapping
    @RequirePermission("SCHEDULE.REQUEST.OWN")
    public ApiResponse<ShiftChangeRequest> submit(@Valid @RequestBody SubmitRequest request) {
        return ApiResponse.ok("Shift change request submitted", shiftChangeRequestService.submit(
                request.getEmployeeId(), request.getFromShiftId(), request.getToShiftId(),
                request.getEffectiveDate(), request.getReason()));
    }

    @PostMapping("/{id}/decide")
    @RequirePermission("SCHEDULE.APPROVE.REPORTING_LINE")
    public ApiResponse<ShiftChangeRequest> decide(@PathVariable Long id,
                                                  @Valid @RequestBody DecideRequest request) {
        return ApiResponse.ok("Decision recorded",
                shiftChangeRequestService.decide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission("SCHEDULE.REQUEST.OWN")
    public ApiResponse<ShiftChangeRequest> cancel(@PathVariable Long id) {
        return ApiResponse.ok("Shift change request cancelled", shiftChangeRequestService.cancel(id));
    }

    @Getter
    @Setter
    public static class SubmitRequest {
        private Long employeeId;
        private Long fromShiftId;
        @NotNull(message = "toShiftId is required")
        private Long toShiftId;
        @NotNull(message = "effectiveDate is required")
        private LocalDate effectiveDate;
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
