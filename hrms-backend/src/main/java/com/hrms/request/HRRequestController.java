package com.hrms.request;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/requests")
public class HRRequestController {

    private final HRRequestService hrRequestService;

    public HRRequestController(HRRequestService hrRequestService) {
        this.hrRequestService = hrRequestService;
    }

    @GetMapping
    @RequirePermission("REQUEST.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long requestTypeId,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(required = false) String dateField,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir) {
        Map<String, String> filters = new HashMap<>();
        if (status != null && !status.isBlank()) filters.put("status", status);
        if (employeeId != null) filters.put("employeeId", String.valueOf(employeeId));
        if (requestTypeId != null) filters.put("requestTypeId", String.valueOf(requestTypeId));
        if (priority != null && !priority.isBlank()) filters.put("priority", priority);
        return ApiResponse.ok(hrRequestService.list(search, filters, activeOnly, dateField, fromDate, toDate, page, size, sortBy, sortDir));
    }

    @PostMapping
    @RequirePermission("REQUEST.SUBMIT")
    public ApiResponse<HRRequest> submit(@Valid @RequestBody HRRequestService.SubmitRequest request) {
        return ApiResponse.ok("Request submitted", hrRequestService.submit(request));
    }

    @GetMapping("/{id}")
    @RequirePermission("REQUEST.VIEW.OWN")
    public ApiResponse<HRRequest> get(@PathVariable Long id) {
        return ApiResponse.ok(hrRequestService.getForCurrentUser(id));
    }

    @PostMapping("/{id}/decide")
    @RequirePermission("REQUEST.APPROVE.DEPARTMENT")
    public ApiResponse<HRRequest> decide(@PathVariable Long id, @Valid @RequestBody HRRequestService.DecideRequest request) {
        return ApiResponse.ok("Decision recorded", hrRequestService.decide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/{id}/comment")
    @RequirePermission("REQUEST.VIEW.OWN")
    public ApiResponse<RequestComment> addComment(@PathVariable Long id, @Valid @RequestBody HRRequestService.AddCommentRequest request) {
        return ApiResponse.ok("Comment added", hrRequestService.addComment(id, request));
    }

    @GetMapping("/{id}/comments")
    @RequirePermission("REQUEST.VIEW.OWN")
    public ApiResponse<List<Map<String, Object>>> comments(@PathVariable Long id) {
        return ApiResponse.ok(hrRequestService.comments(id));
    }

    @GetMapping("/work-queue")
    @RequirePermission("REQUEST.APPROVE.DEPARTMENT")
    public ApiResponse<List<Map<String, Object>>> workQueue() {
        return ApiResponse.ok(hrRequestService.workQueue());
    }

    @GetMapping("/aging-report")
    @RequirePermission("REQUEST.REPORT.VIEW")
    public ApiResponse<List<Map<String, Object>>> agingReport() {
        return ApiResponse.ok(hrRequestService.agingReport());
    }

    @GetMapping("/export")
    @RequirePermission("REQUEST.REPORT.VIEW")
    public ResponseEntity<byte[]> export() {
        return hrRequestService.exportAgingReport();
    }
}
