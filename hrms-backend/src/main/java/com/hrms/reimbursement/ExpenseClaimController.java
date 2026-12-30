package com.hrms.reimbursement;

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
@RequestMapping("/api/reimbursement")
public class ExpenseClaimController {

    private final ExpenseClaimService claimService;

    public ExpenseClaimController(ExpenseClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/dashboard")
    @RequirePermission("REIMBURSEMENT.VIEW.OWN")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(claimService.dashboard());
    }

    @GetMapping("/claims")
    @RequirePermission("REIMBURSEMENT.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(required = false) String dateField,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir) {
        Map<String, String> filters = new HashMap<>();
        if (status != null && !status.isBlank()) filters.put("status", status);
        if (employeeId != null) filters.put("employeeId", String.valueOf(employeeId));
        if (categoryId != null) filters.put("categoryId", String.valueOf(categoryId));
        return ApiResponse.ok(claimService.listClaims(search, filters, activeOnly, dateField, fromDate, toDate, page, size, sortBy, sortDir));
    }

    @PostMapping("/claims")
    @RequirePermission("REIMBURSEMENT.SUBMIT")
    public ApiResponse<ExpenseClaim> submit(@Valid @RequestBody ExpenseClaimService.SubmitClaimRequest request) {
        return ApiResponse.ok("Claim submitted", claimService.submitClaim(request));
    }

    @GetMapping("/claims/{id}")
    @RequirePermission("REIMBURSEMENT.VIEW.OWN")
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.ok(claimService.claimDetails(id));
    }

    @PostMapping("/claims/{id}/manager-decide")
    @RequirePermission("REIMBURSEMENT.APPROVE.REPORTING_LINE")
    public ApiResponse<ExpenseClaim> managerDecide(@PathVariable Long id,
                                                   @Valid @RequestBody ExpenseClaimService.DecideRequest request) {
        return ApiResponse.ok("Decision recorded", claimService.managerDecide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/claims/{id}/finance-verify")
    @RequirePermission("REIMBURSEMENT.PAYMENT.UPDATE")
    public ApiResponse<ExpenseClaim> financeVerify(@PathVariable Long id,
                                                   @Valid @RequestBody ExpenseClaimService.DecideRequest request) {
        return ApiResponse.ok("Verification recorded", claimService.financeVerify(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/claims/{id}/payment")
    @RequirePermission("REIMBURSEMENT.PAYMENT.UPDATE")
    public ApiResponse<ReimbursementPayment> recordPayment(@PathVariable Long id,
                                                           @Valid @RequestBody ExpenseClaimService.PaymentRequest request) {
        return ApiResponse.ok("Payment recorded", claimService.recordPayment(id, request.getReferenceNumber(),
                request.getPaymentDate(), request.getRemarks()));
    }

    @GetMapping("/manager-queue")
    @RequirePermission("REIMBURSEMENT.APPROVE.REPORTING_LINE")
    public ApiResponse<List<Map<String, Object>>> managerQueue() {
        return ApiResponse.ok(claimService.managerQueue());
    }

    @GetMapping("/finance-queue")
    @RequirePermission("REIMBURSEMENT.PAYMENT.UPDATE")
    public ApiResponse<List<Map<String, Object>>> financeQueue() {
        return ApiResponse.ok(claimService.financeQueue());
    }

    @GetMapping("/reports")
    @RequirePermission("REIMBURSEMENT.REPORT.VIEW")
    public ApiResponse<Map<String, Object>> reports(@RequestParam(required = false) LocalDate from,
                                                    @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(claimService.reports(from, to));
    }

    @GetMapping("/export")
    @RequirePermission("REIMBURSEMENT.REPORT.VIEW")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        return claimService.exportReport(from, to);
    }
}
