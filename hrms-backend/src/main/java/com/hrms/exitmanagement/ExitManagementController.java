package com.hrms.exitmanagement;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exit")
public class ExitManagementController {

    private final ExitManagementService service;

    public ExitManagementController(ExitManagementService service) {
        this.service = service;
    }

    @PostMapping("/requests")
    @RequirePermission("EXIT.INITIATE")
    public ApiResponse<ExitRequest> initiate(@RequestBody ExitRequest request) {
        return ApiResponse.ok("Exit request submitted", service.initiate(request));
    }

    @GetMapping("/requests")
    @RequirePermission("EXIT.VIEW.DEPARTMENT")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        return ApiResponse.ok(service.list(status));
    }

    @GetMapping("/requests/{id}")
    @RequirePermission("EXIT.VIEW.DEPARTMENT")
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping("/requests/{id}/review")
    @RequirePermission("EXIT.APPROVE.DEPARTMENT")
    public ApiResponse<ExitRequest> review(@PathVariable Long id, @RequestBody ExitManagementService.ReviewRequest request) {
        return ApiResponse.ok("Review recorded", service.review(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/requests/{id}/confirm")
    @RequirePermission("EXIT.MANAGE")
    public ApiResponse<ExitRequest> confirm(@PathVariable Long id, @RequestBody ExitManagementService.ReviewRequest request) {
        return ApiResponse.ok("Exit confirmed", service.confirm(id, request.getDecision(), request.getComments()));
    }

    @GetMapping("/clearance")
    @RequirePermission("EXIT.CLEARANCE.VIEW")
    public ApiResponse<List<ClearanceTask>> clearance(@RequestParam Long exitRequestId) {
        return ApiResponse.ok(service.clearanceTasks(exitRequestId));
    }

    @PostMapping("/clearance/tasks")
    @RequirePermission("EXIT.MANAGE")
    public ApiResponse<List<ClearanceTask>> createTasks(@RequestParam Long exitRequestId, @RequestBody List<ClearanceTask> tasks) {
        return ApiResponse.ok("Clearance tasks created", service.createTasks(exitRequestId, tasks));
    }

    @PutMapping("/clearance/tasks/{id}")
    @RequirePermission("EXIT.CLEARANCE.UPDATE")
    public ApiResponse<ClearanceTask> clearTask(@PathVariable Long id, @RequestBody ExitManagementService.ReviewRequest request) {
        return ApiResponse.ok("Clearance task updated", service.clearTask(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/interviews")
    @RequirePermission(value = "EXIT.MANAGE", sensitive = true, sensitiveEntity = "EXIT_INTERVIEW")
    public ApiResponse<ExitInterview> recordInterview(@RequestBody ExitInterview request) {
        return ApiResponse.ok("Exit interview recorded", service.recordInterview(request));
    }

    @GetMapping("/interviews")
    @RequirePermission(value = "EXIT.MANAGE", sensitive = true, sensitiveEntity = "EXIT_INTERVIEW")
    public ApiResponse<List<ExitInterview>> interviews(@RequestParam(required = false) Long exitRequestId) {
        return ApiResponse.ok(service.interviews(exitRequestId));
    }

    @PostMapping("/settlements")
    @RequirePermission(value = "EXIT.MANAGE", sensitive = true, sensitiveEntity = "FINAL_SETTLEMENT")
    public ApiResponse<FinalSettlementInput> saveSettlement(@RequestBody FinalSettlementInput request) {
        return ApiResponse.ok("Settlement saved", service.saveSettlement(request));
    }

    @GetMapping("/settlements")
    @RequirePermission(value = "EXIT.MANAGE", sensitive = true, sensitiveEntity = "FINAL_SETTLEMENT")
    public ApiResponse<List<FinalSettlementInput>> settlements(@RequestParam(required = false) Long exitRequestId) {
        return ApiResponse.ok(service.settlements(exitRequestId));
    }

    @GetMapping("/reports")
    @RequirePermission("EXIT.VIEW.DEPARTMENT")
    public ApiResponse<Map<String, Object>> report() {
        return ApiResponse.ok(service.report());
    }
}
