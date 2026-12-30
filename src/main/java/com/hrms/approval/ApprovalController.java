package com.hrms.approval;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.data.domain.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final ApprovalService approvalService;
    private final ApprovalStepRepository stepRepository;
    private final ApprovalActionRepository actionRepository;

    public ApprovalController(ApprovalService approvalService,
                              ApprovalStepRepository stepRepository,
                              ApprovalActionRepository actionRepository) {
        this.approvalService = approvalService;
        this.stepRepository = stepRepository;
        this.actionRepository = actionRepository;
    }

    @GetMapping("/pending")
    public ApiResponse<List<ApprovalAction>> pending(@RequestParam(required = false) String documentType) {
        return ApiResponse.ok(approvalService.pendingForCurrentUser(documentType));
    }

    @GetMapping("/history/{documentType}/{documentId}")
    public ApiResponse<List<ApprovalAction>> history(@PathVariable String documentType, @PathVariable Long documentId) {
        return ApiResponse.ok(approvalService.history(documentType.toUpperCase(), documentId));
    }

    @PostMapping("/{documentType}/{documentId}/decide")
    public ApiResponse<Map<String, String>> decide(@PathVariable String documentType,
                                                   @PathVariable Long documentId,
                                                   @RequestBody Map<String, String> body) {
        String type = documentType.toUpperCase();
        String permission = approvalService.defaultApprovalPermission(type);
        String status = approvalService.decide(type, documentId, body.get("decision"), body.get("comments"), permission);
        return ApiResponse.ok("Decision recorded", Map.of("status", status));
    }

    @GetMapping("/steps")
    @RequirePermission("APPROVAL.WORKFLOW.MANAGE")
    public ApiResponse<List<ApprovalStep>> steps() {
        return ApiResponse.ok(stepRepository.findAllByOrderByDocumentTypeAscStepOrderAsc());
    }

    @PostMapping("/steps")
    @RequirePermission("APPROVAL.WORKFLOW.MANAGE")
    public ApiResponse<ApprovalStep> saveStep(@RequestBody ApprovalStep step) {
        return ApiResponse.ok("Approval step saved", stepRepository.save(step));
    }

    @GetMapping("/actions")
    @RequirePermission("AUDIT.VIEW.ALL")
    public ApiResponse<PageResponse<ApprovalAction>> allActions(@RequestParam(defaultValue = "0") int page,
                                                                 @RequestParam(defaultValue = "25") int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, size), Sort.by(Sort.Direction.DESC, "id"));
        Page<ApprovalAction> result = actionRepository.findAll(pageable);
        return ApiResponse.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast()));
    }
}
