package com.hrms.pdf;

import com.hrms.security.RequirePermission;
import com.hrms.util.StringFormatUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pdf")
public class PdfController {

    private final PdfGenerationService pdfService;

    public PdfController(PdfGenerationService pdfService) {
        this.pdfService = pdfService;
    }

    @GetMapping("/payslips/{id}")
    @RequirePermission(value = "PAYROLL.VIEW.OWN", sensitive = true, sensitiveEntity = "PAYSLIP_PDF")
    public ResponseEntity<byte[]> payslip(@PathVariable Long id) {
        return pdfResponse("payslip-" + id + ".pdf", pdfService.generatePayslipPdf(id));
    }

    @GetMapping("/letters/{id}")
    @RequirePermission("DOCUMENT.LETTER.REQUEST")
    public ResponseEntity<byte[]> letter(@PathVariable Long id) {
        return pdfResponse("hr-letter-" + id + ".pdf", pdfService.generateLetterPdf(id));
    }

    @GetMapping("/employees/{id}/profile")
    @RequirePermission(value = "EMPLOYEE.VIEW.OWN", sensitive = true, sensitiveEntity = "EMPLOYEE_PDF")
    public ResponseEntity<byte[]> employeeProfile(@PathVariable Long id) {
        return pdfResponse("employee-profile-" + id + ".pdf", pdfService.generateEmployeeProfilePdf(id));
    }

    @GetMapping("/payroll-runs/{id}")
    @RequirePermission(value = "PAYROLL.VIEW.ALL", sensitive = true, sensitiveEntity = "PAYROLL_RUN_PDF")
    public ResponseEntity<byte[]> payrollRun(@PathVariable Long id) {
        return pdfResponse("payroll-run-" + id + ".pdf", pdfService.generatePayrollRunReportPdf(id));
    }

    @GetMapping("/payroll-runs/{id}/payslips-zip")
    @RequirePermission(value = "PAYROLL.VIEW.ALL", sensitive = true, sensitiveEntity = "PAYROLL_ZIP")
    public ResponseEntity<byte[]> payrollRunZip(@PathVariable Long id) {
        byte[] zip = pdfService.generatePayrollRunPayslipsZip(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payroll-run-" + id + "-payslips.zip\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(zip);
    }

    @GetMapping("/audit-report")
    @RequirePermission(value = "AUDIT.VIEW.ALL", sensitive = true, sensitiveEntity = "AUDIT_REPORT_PDF")
    public ResponseEntity<byte[]> auditReport(@RequestParam(defaultValue = "7") int days) {
        return pdfResponse("security-audit-report-" + days + "d.pdf", pdfService.generateAuditSecurityReportPdf(days));
    }

    @GetMapping("/training-certificates/{assignmentId}")
    @RequirePermission("TRAINING.VIEW")
    public ResponseEntity<byte[]> trainingCertificate(@PathVariable Long assignmentId) {
        return pdfResponse("training-certificate-" + assignmentId + ".pdf",
                pdfService.generateTrainingCertificatePdf(assignmentId));
    }

    private ResponseEntity<byte[]> pdfResponse(String filename, byte[] bytes) {
        String safe = StringFormatUtil.sanitizeFilename(filename, "document.pdf");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safe + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }
}
