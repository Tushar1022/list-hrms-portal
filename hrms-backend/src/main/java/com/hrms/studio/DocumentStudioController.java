package com.hrms.studio;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import com.hrms.util.StringFormatUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/studio")
public class DocumentStudioController {

    private final DocumentGenerationService generationService;
    private final StudioDocumentTemplateService templateService;

    public DocumentStudioController(DocumentGenerationService generationService,
                                    StudioDocumentTemplateService templateService) {
        this.generationService = generationService;
        this.templateService = templateService;
    }

    @GetMapping("/catalog")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ApiResponse<Map<String, Object>> catalog() {
        Map<String, Object> catalog = new LinkedHashMap<>();
        catalog.put("categories", DocumentType.catalogGrouped());
        catalog.put("formats", Arrays.stream(DocumentFormat.values())
                .map(f -> Map.of("name", f.name(), "extension", f.extension(), "contentType", f.contentType()))
                .toList());
        catalog.put("documentCount", DocumentType.values().length);
        catalog.put("builderCount", generationService.supportedBuilders());
        catalog.put("templateCount", templateService.list().size());
        return ApiResponse.ok(catalog);
    }

    @PostMapping("/generate")
    @RequirePermission(value = "DOCUMENT.STUDIO.GENERATE", sensitive = true, sensitiveEntity = "STUDIO_DOCUMENT")
    public ResponseEntity<byte[]> generate(@RequestBody StudioGenerateRequest request) {
        DocumentType type = DocumentType.from(request.documentType());
        StudioGenerationResult result = generationService.generateDetailed(
                type, request.employeeId(), request.overrides(), request.format(), request.filename());
        return fileResponse(result);
    }

    @PostMapping("/batch")
    @RequirePermission(value = "DOCUMENT.STUDIO.GENERATE", sensitive = true, sensitiveEntity = "STUDIO_DOCUMENT_BATCH")
    public ResponseEntity<byte[]> batch(@RequestBody StudioBatchRequest request) {
        List<DocumentType> types = request.documentTypes() == null || request.documentTypes().isEmpty()
                ? List.of(DocumentType.PAYSLIP)
                : request.documentTypes().stream().map(DocumentType::from).toList();
        StudioGenerationResult result = generationService.generateBatch(
                request.employeeIds(), types, request.format(), request.overrides(), request.filename());
        return fileResponse(result);
    }

    @GetMapping("/documents")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ApiResponse<PageResponse<GeneratedDocument>> history(
            @RequestParam(required = false) String documentType,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.ok(generationService.history(documentType, format, employeeId, search, page, size));
    }

    @GetMapping("/documents/{id}/download")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        return fileResponse(generationService.download(id));
    }

    @GetMapping("/verify/{token}")
    @RequirePermission("DOCUMENT.STUDIO.VERIFY")
    public ApiResponse<Map<String, Object>> verify(@PathVariable String token) {
        return ApiResponse.ok(generationService.verify(token));
    }

    @GetMapping("/preview")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ResponseEntity<String> preview(@RequestParam String documentType,
                                          @RequestParam(required = false) Long employeeId) {
        String html = generationService.previewHtml(DocumentType.from(documentType), employeeId, Map.of());
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }

    @GetMapping("/metrics")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ApiResponse<Map<String, Object>> metrics() {
        return ApiResponse.ok(generationService.metrics());
    }

    private ResponseEntity<byte[]> fileResponse(StudioGenerationResult result) {
        String safe = StringFormatUtil.sanitizeFilename(result.filename(), "document.bin");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safe + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Document-Reference", result.referenceNo())
                .header("X-Verification-Token", result.verificationToken())
                .header("X-Checksum-Sha256", result.checksum())
                .header("X-Document-Id", String.valueOf(result.documentId()))
                .contentType(MediaType.parseMediaType(result.contentType()))
                .body(result.bytes());
    }
}
