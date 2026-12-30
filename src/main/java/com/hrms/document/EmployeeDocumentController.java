package com.hrms.document;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import lombok.Getter;
import lombok.Setter;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class EmployeeDocumentController {

    private final EmployeeDocumentService service;

    public EmployeeDocumentController(EmployeeDocumentService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePermission("DOCUMENT.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> list(@RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "25") int size,
                                                               @RequestParam(required = false) String search,
                                                               @RequestParam(required = false) String status,
                                                               @RequestParam(required = false) Long employeeId,
                                                               @RequestParam(required = false) String sortBy,
                                                               @RequestParam(required = false) String sortDir) {
        return ApiResponse.ok(service.list(search, status, employeeId, page, size, sortBy, sortDir));
    }

    @GetMapping("/{id}")
    @RequirePermission("DOCUMENT.VIEW.OWN")
    public ApiResponse<EmployeeDocument> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping(consumes = {"multipart/form-data"})
    @RequirePermission("DOCUMENT.UPLOAD")
    public ApiResponse<EmployeeDocument> upload(@RequestParam(required = false) Long employeeId,
                                                @RequestParam String documentType,
                                                @RequestParam String title,
                                                @RequestParam(required = false) String description,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
                                                @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok("Document uploaded", service.upload(employeeId, documentType, title, description, expiryDate, file));
    }

    @GetMapping("/{id}/download")
    @RequirePermission("DOCUMENT.VIEW.OWN")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        return service.download(id);
    }

    @PostMapping("/{id}/verify")
    @RequirePermission("DOCUMENT.VERIFY")
    public ApiResponse<EmployeeDocument> verify(@PathVariable Long id, @RequestBody VerifyRequest request) {
        return ApiResponse.ok("Document verified", service.verify(id, request.getDecision(), request.getRemarks()));
    }

    @GetMapping("/expiry-report")
    @RequirePermission("DOCUMENT.VIEW.OWN")
    public ApiResponse<List<Map<String, Object>>> expiryReport(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(service.expiryReport(days));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("DOCUMENT.VERIFY")
    public ApiResponse<EmployeeDocument> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Document deactivated", service.deactivate(id));
    }

    @Getter
    @Setter
    public static class VerifyRequest {
        private String decision;
        private String remarks;
    }
}
