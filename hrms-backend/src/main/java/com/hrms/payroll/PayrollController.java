package com.hrms.payroll;

import com.hrms.common.ApiResponse;
import com.hrms.lifecycle.SalaryRevision;
import com.hrms.lifecycle.SalaryRevisionRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {

    private final PayrollService payrollService;
    private final SalaryRevisionRepository salaryRevisionRepository;
    private final DataScopeHelper dataScopeHelper;

    public PayrollController(PayrollService payrollService,
                             SalaryRevisionRepository salaryRevisionRepository,
                             DataScopeHelper dataScopeHelper) {
        this.payrollService = payrollService;
        this.salaryRevisionRepository = salaryRevisionRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @PostMapping("/inputs")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<PayrollInput> addInput(@Valid @RequestBody PayrollService.AddInputRequest request) {
        return ApiResponse.ok("Payroll input added", payrollService.addInput(request));
    }

    @GetMapping("/inputs")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<List<PayrollInput>> listInputs(@RequestParam(required = false) Long periodId) {
        return ApiResponse.ok(payrollService.listInputs(periodId));
    }

    @PostMapping("/calculate")
    @RequirePermission("PAYROLL.PROCESS")
    public ApiResponse<Map<String, Object>> calculate(@RequestParam(required = false) Long periodId,
                                                      @RequestBody(required = false) CalculateRequest request) {
        Long targetPeriodId = periodId != null ? periodId : (request == null ? null : request.getPeriodId());
        if (targetPeriodId == null) throw new com.hrms.common.BusinessException("periodId is required");
        return ApiResponse.ok("Payroll calculated", payrollService.calculate(targetPeriodId));
    }

    @GetMapping("/preview")
    @RequirePermission("PAYROLL.PROCESS")
    public ApiResponse<Map<String, Object>> preview(@RequestParam Long periodId) {
        return ApiResponse.ok(payrollService.preview(periodId));
    }

    @GetMapping("/runs")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<List<Map<String, Object>>> listRuns() {
        return ApiResponse.ok(payrollService.listRuns());
    }

    @GetMapping("/runs/{id}")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<Map<String, Object>> getRun(@PathVariable Long id) {
        return ApiResponse.ok(payrollService.getRun(id));
    }

    @PostMapping("/runs/{id}/approve")
    @RequirePermission("PAYROLL.APPROVE")
    public ApiResponse<PayrollRun> approveRun(@PathVariable Long id) {
        return ApiResponse.ok("Payroll run approved", payrollService.approveRun(id));
    }

    @PostMapping("/runs/{id}/finalize")
    @RequirePermission("PAYROLL.PROCESS")
    public ApiResponse<Map<String, Object>> finalizeRun(@PathVariable Long id) {
        return ApiResponse.ok("Payroll run finalized", payrollService.finalizeRun(id));
    }

    @GetMapping("/payslips")
    @RequirePermission("PAYROLL.VIEW.OWN")
    public ApiResponse<List<Map<String, Object>>> listPayslips() {
        return ApiResponse.ok(payrollService.listPayslips());
    }

    @GetMapping("/payslips/{id}")
    @RequirePermission(value = "PAYROLL.VIEW.OWN", sensitive = true, sensitiveEntity = "PAYSLIP")
    public ApiResponse<Map<String, Object>> getPayslip(@PathVariable Long id) {
        return ApiResponse.ok(payrollService.getPayslip(id));
    }

    @PostMapping("/payslips/{id}/download")
    @RequirePermission(value = "PAYROLL.VIEW.OWN", sensitive = true, sensitiveEntity = "PAYSLIP")
    public ApiResponse<Map<String, Object>> downloadPayslip(@PathVariable Long id) {
        return ApiResponse.ok(payrollService.downloadPayslip(id));
    }

    @GetMapping("/reports")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<List<Map<String, Object>>> reports() {
        return ApiResponse.ok(payrollService.reports());
    }

    @GetMapping("/export")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ResponseEntity<byte[]> export() {
        return payrollService.exportReport();
    }

    @GetMapping("/salary-revisions")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<List<SalaryRevision>> salaryRevisions() {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("PAYROLL.VIEW.ALL");
        List<SalaryRevision> revisions = salaryRevisionRepository.findAll().stream()
                .filter(r -> allowed == null || allowed.contains(r.getEmployeeId()))
                .toList();
        return ApiResponse.ok(revisions);
    }

    public static class CalculateRequest {
        private Long periodId;

        public Long getPeriodId() {
            return periodId;
        }

        public void setPeriodId(Long periodId) {
            this.periodId = periodId;
        }
    }
}
