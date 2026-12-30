package com.hrms.bulk;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/bulk")
public class BulkImportController {

    private final BulkImportService service;

    public BulkImportController(BulkImportService service) {
        this.service = service;
    }

    @PostMapping("/employees/import")
    @RequirePermission("EMPLOYEE.IMPORT")
    public ApiResponse<Map<String, Object>> importEmployees(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok("Employee import completed", service.importEmployees(file));
    }

    @GetMapping("/employees/template")
    @RequirePermission("EMPLOYEE.EXPORT")
    public ResponseEntity<byte[]> employeeTemplate() {
        return service.employeeTemplate();
    }

    @GetMapping("/employees/export")
    @RequirePermission("EMPLOYEE.EXPORT")
    public ResponseEntity<byte[]> exportEmployees() {
        return service.exportEmployeesCsv();
    }

    @GetMapping("/export/{dataset}")
    @RequirePermission({
            "REPORT.EXPORT", "EMPLOYEE.EXPORT", "EMPLOYEE.VIEW.OWN",
            "LEAVE.VIEW.OWN", "LEAVE.REPORT.VIEW", "ATTENDANCE.VIEW.OWN", "REPORT.ATTENDANCE.VIEW",
            "REIMBURSEMENT.VIEW.OWN", "REIMBURSEMENT.REPORT.VIEW", "REPORT.REIMBURSEMENT.VIEW",
            "PAYROLL.VIEW.OWN", "PAYROLL.VIEW.ALL", "ORG.MASTER.VIEW", "TRAINING.VIEW", "TRAINING.REPORT.VIEW"
    })
    public ResponseEntity<byte[]> exportDataset(@PathVariable String dataset) {
        return service.exportDatasetCsv(dataset);
    }

    @PostMapping("/export/xlsx/{dataset}")
    @RequirePermission("REPORT.EXPORT")
    public ResponseEntity<byte[]> exportDatasetXlsx(@PathVariable String dataset) {
        return service.exportDatasetXlsx(dataset);
    }
}
