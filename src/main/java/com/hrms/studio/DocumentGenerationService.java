package com.hrms.studio;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrms.audit.AuditService;
import com.hrms.common.BaseEntity;
import com.hrms.common.BusinessException;
import com.hrms.common.PageResponse;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.common.SpecificationBuilder;
import com.hrms.security.DataScope;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.util.HashUtil;
import com.hrms.util.StringFormatUtil;
import com.hrms.util.ZipArchiveUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DocumentGenerationService {

    private final DocumentBuilderRegistry registry;
    private final StudioDataResolver data;
    private final GeneratedDocumentRepository documentRepo;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;
    private final ObjectMapper objectMapper;

    @Value("${app.storage.path:storage}")
    private String storagePath;

    public DocumentGenerationService(DocumentBuilderRegistry registry,
                                     StudioDataResolver data,
                                     GeneratedDocumentRepository documentRepo,
                                     AuditService auditService,
                                     DataScopeHelper dataScopeHelper,
                                     ObjectMapper objectMapper) {
        this.registry = registry;
        this.data = data;
        this.documentRepo = documentRepo;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
        this.objectMapper = objectMapper;
    }

    public byte[] generate(DocumentType type, Long employeeId, Map<String, String> overrides, String format) {
        return generateDetailed(type, employeeId, overrides, format, null).bytes();
    }

    @Transactional
    public StudioGenerationResult generateDetailed(DocumentType type, Long employeeId,
                                                   Map<String, String> overrides, String format,
                                                   String filename) {
        DocumentFormat targetFormat = resolveFormat(type, format);
        Map<String, String> safeOverrides = overrides == null ? Map.of() : overrides;
        checkScope(type, employeeId);

        String referenceNo = nextReferenceNo(type);
        String token = newToken(referenceNo, type);
        DocumentSpec spec = registry.build(type, employeeId, safeOverrides, referenceNo, token, data);
        byte[] bytes = render(spec, targetFormat);
        String checksum = HashUtil.sha256Hex(bytes);
        spec = withChecksum(spec, checksum);
        bytes = render(spec, targetFormat);
        checksum = HashUtil.sha256Hex(bytes);

        GeneratedDocument saved = persist(type, employeeId, referenceNo, token, checksum,
                targetFormat, spec.title(), bytes, safeOverrides);
        audit(type, saved.getId(), referenceNo, employeeId, "GENERATE");
        String finalFilename = StringFormatUtil.sanitizeFilename(
                filename != null && !filename.isBlank() ? filename : defaultFilename(type, employeeId, targetFormat),
                "document." + targetFormat.extension());
        return new StudioGenerationResult(bytes, finalFilename, targetFormat.contentType(), targetFormat,
                referenceNo, token, checksum, saved.getId(), spec.title(), saved.getGeneratedAt());
    }

    @Transactional
    public StudioGenerationResult generateBatch(List<Long> employeeIds, List<DocumentType> types,
                                                String format, Map<String, String> overrides,
                                                String filename) {
        List<Long> safeEmployees = employeeIds == null ? List.of() : employeeIds.stream().filter(Objects::nonNull).distinct().toList();
        List<DocumentType> safeTypes = types == null || types.isEmpty()
                ? List.of(DocumentType.PAYSLIP) : types.stream().filter(Objects::nonNull).distinct().toList();
        if (safeEmployees.isEmpty()) safeEmployees = List.of((Long) null);
        if (safeTypes.size() * Math.max(1, safeEmployees.size()) > 200) {
            throw new BusinessException("Batch limit exceeded: maximum 200 documents per archive");
        }
        Map<String, byte[]> archive = new LinkedHashMap<>();
        boolean anySensitive = false;
        for (DocumentType type : safeTypes) {
            DocumentFormat targetFormat = resolveFormat(type, format);
            for (Long employeeId : safeEmployees) {
                checkScope(type, employeeId);
                String referenceNo = nextReferenceNo(type);
                String token = newToken(referenceNo, type);
                DocumentSpec spec = registry.build(type, employeeId,
                        overrides == null ? Map.of() : overrides, referenceNo, token, data);
                byte[] rendered = render(spec, targetFormat);
                String checksum = HashUtil.sha256Hex(rendered);
                rendered = render(withChecksum(spec, checksum), targetFormat);
                GeneratedDocument saved = persist(type, employeeId, referenceNo, token,
                        HashUtil.sha256Hex(rendered), targetFormat, spec.title(), rendered,
                        overrides == null ? Map.of() : overrides);
                audit(type, saved.getId(), referenceNo, employeeId, "BATCH_GENERATE");
                anySensitive |= type.sensitive();
                String code = employeeId == null ? "ORG" : String.valueOf(employeeId);
                archive.put(String.format("%s_%s_%s.%s", type.code(), code,
                        referenceNo.substring(Math.max(0, referenceNo.length() - 8)),
                        targetFormat.extension()), rendered);
            }
        }
        byte[] zip = ZipArchiveUtil.createZip(archive);
        String referenceNo = "ZIP-" + LocalDate.now().getYear() + "-" + HashUtil.secureAlphanumeric(8);
        String token = newToken(referenceNo, DocumentType.CUSTOM_LETTER);
        String checksum = HashUtil.sha256Hex(zip);
        GeneratedDocument batchDoc = persist(DocumentType.CUSTOM_LETTER, null, referenceNo, token,
                checksum, DocumentFormat.ZIP, "Document Studio Batch Archive (" + archive.size() + " files)",
                zip, Map.of("batchSize", String.valueOf(archive.size())));
        if (anySensitive) {
            auditService.logSensitiveAccess(actor(), "STUDIO_DOCUMENT_BATCH", batchDoc.getId(),
                    "SENSITIVE_BATCH", "Generated sensitive batch archive " + referenceNo);
        }
        String finalFilename = StringFormatUtil.sanitizeFilename(
                filename != null && !filename.isBlank() ? filename : "studio-batch-" + referenceNo + ".zip",
                "studio-batch.zip");
        return new StudioGenerationResult(zip, finalFilename, DocumentFormat.ZIP.contentType(),
                DocumentFormat.ZIP, referenceNo, token, checksum, batchDoc.getId(),
                batchDoc.getTitle(), batchDoc.getGeneratedAt());
    }

    public String previewHtml(DocumentType type, Long employeeId, Map<String, String> overrides) {
        checkScope(type, employeeId);
        String referenceNo = "PREVIEW-" + type.code() + "-" + HashUtil.secureAlphanumeric(6);
        String token = newToken(referenceNo, type);
        DocumentSpec spec = registry.build(type, employeeId,
                overrides == null ? Map.of() : overrides, referenceNo, token, data);
        return StudioHtmlRenderer.html(spec);
    }

    @Transactional(readOnly = true)
    public PageResponse<GeneratedDocument> history(String documentType, String format, Long employeeId,
                                                   String search, int page, int size) {
        Map<String, String> filters = new LinkedHashMap<>();
        if (documentType != null && !documentType.isBlank()) {
            filters.put("documentType", DocumentType.from(documentType).name());
        }
        if (format != null && !format.isBlank()) filters.put("format", DocumentFormat.from(format).name());
        if (employeeId != null) filters.put("employeeId", String.valueOf(employeeId));
        Specification<GeneratedDocument> spec = SpecificationBuilder.build(
                GeneratedDocument.class, search, filters, null, null, null, null);
        String sortBy = "generatedAt";
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, sortBy));
        var result = documentRepo.findAll(spec, pageable);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional
    public StudioGenerationResult download(Long id) {
        GeneratedDocument doc = documentRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("GeneratedDocument", id));
        checkScope(doc.getDocumentType(), doc.getEmployeeId());
        byte[] bytes = loadArchived(doc);
        if (bytes == null) {
            String referenceNo = doc.getReferenceNo();
            DocumentSpec spec = registry.build(doc.getDocumentType(), doc.getEmployeeId(), Map.of(),
                    referenceNo, doc.getVerificationToken(), data);
            bytes = render(withChecksum(spec, doc.getSha256Checksum()), doc.getFormat());
        }
        String filename = StringFormatUtil.sanitizeFilename(
                doc.getReferenceNo() + "." + doc.getFormat().extension(), "document.bin");
        audit(doc.getDocumentType(), doc.getId(), doc.getReferenceNo(), doc.getEmployeeId(), "DOWNLOAD");
        return new StudioGenerationResult(bytes, filename, doc.getFormat().contentType(), doc.getFormat(),
                doc.getReferenceNo(), doc.getVerificationToken(), doc.getSha256Checksum(),
                doc.getId(), doc.getTitle(), doc.getGeneratedAt());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verify(String token) {
        GeneratedDocument doc = documentRepo.findByVerificationToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Document verification token not found"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", true);
        result.put("referenceNo", doc.getReferenceNo());
        result.put("documentType", doc.getDocumentType().name());
        result.put("title", doc.getTitle());
        result.put("format", doc.getFormat().name());
        result.put("checksum", doc.getSha256Checksum());
        result.put("generatedAt", doc.getGeneratedAt());
        result.put("generatedBy", doc.getGeneratedBy());
        result.put("organization", data.orgName());
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> metrics() {
        Map<String, Object> byType = new LinkedHashMap<>();
        for (Object[] row : documentRepo.countByType()) {
            byType.put(String.valueOf(row[0]), row[1]);
        }
        Map<String, Object> byFormat = new LinkedHashMap<>();
        for (Object[] row : documentRepo.countByFormat()) {
            byFormat.put(String.valueOf(row[0]), row[1]);
        }
        List<Map<String, Object>> combination = new ArrayList<>();
        for (Object[] row : documentRepo.countByTypeAndFormat()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("documentType", String.valueOf(row[0]));
            item.put("format", String.valueOf(row[1]));
            item.put("count", row[2]);
            combination.add(item);
        }
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("totalDocuments", documentRepo.count());
        metrics.put("byType", byType);
        metrics.put("byFormat", byFormat);
        metrics.put("byTypeAndFormat", combination);
        metrics.put("catalogSize", DocumentType.values().length);
        metrics.put("supportedBuilders", registry.supportedCount());
        return metrics;
    }

    public int supportedBuilders() {
        return registry.supportedCount();
    }

    public byte[] render(DocumentSpec spec, DocumentFormat format) {
        return switch (format) {
            case PDF -> DocumentDesign.renderPdf(spec);
            case HTML -> StudioHtmlRenderer.render(spec);
            case CSV -> StudioCsvRenderer.render(spec);
            case XLSX -> StudioXlsxRenderer.render(spec);
            case ZIP -> ZipArchiveUtil.createZip(Map.of(
                    spec.referenceNo() + ".pdf", DocumentDesign.renderPdf(spec)));
        };
    }

    private DocumentSpec withChecksum(DocumentSpec spec, String checksum) {
        return new DocumentSpec(
                spec.documentType(), spec.title(), spec.subtitle(), spec.category(), spec.referenceNo(),
                spec.issueDate(), spec.organizationName(), spec.organizationTagline(), spec.organizationAddress(),
                spec.recipientName(), spec.recipientLines(), spec.keyValues(), spec.paragraphs(), spec.sections(),
                spec.table(), spec.callout(), spec.showLetterhead(), spec.showQrVerification(), spec.showSignature(),
                spec.signatureLeftLabel(), spec.signatureRightLabel(), spec.watermark(), spec.accentColor(),
                spec.verificationToken(), checksum == null ? null : checksum.substring(0, Math.min(20, checksum.length())),
                spec.landscape(), spec.metadata());
    }

    private GeneratedDocument persist(DocumentType type, Long employeeId, String referenceNo, String token,
                                      String checksum, DocumentFormat format, String title, byte[] bytes,
                                      Map<String, String> overrides) {
        GeneratedDocument doc = new GeneratedDocument();
        doc.setDocumentType(type);
        doc.setReferenceNo(referenceNo);
        doc.setTitle(title == null ? type.label() : StringFormatUtil.safeTruncate(title, 200));
        doc.setEmployeeId(employeeId);
        doc.setFormat(format);
        doc.setVerificationToken(token);
        doc.setSha256Checksum(checksum);
        doc.setFileSize(bytes.length);
        doc.setGeneratedBy(actor());
        doc.setGeneratedAt(LocalDateTime.now());
        doc.setPayloadRef(payloadJson(type, employeeId, format, referenceNo, overrides));
        doc.setMetadataJson(metadataJson(type, format, bytes.length));
        doc.setArchivedFilePath(archive(referenceNo, format, bytes));
        return documentRepo.save(doc);
    }

    private String payloadJson(DocumentType type, Long employeeId, DocumentFormat format,
                               String referenceNo, Map<String, String> overrides) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("documentType", type.name());
        payload.put("employeeId", employeeId);
        payload.put("format", format.name());
        payload.put("referenceNo", referenceNo);
        payload.put("overrideKeys", overrides == null ? List.of() : new ArrayList<>(overrides.keySet()));
        return writeJson(payload);
    }

    private String metadataJson(DocumentType type, DocumentFormat format, long size) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("sensitive", type.sensitive());
        metadata.put("category", type.category().name());
        metadata.put("permissionHint", type.permissionHint());
        metadata.put("size", size);
        return writeJson(metadata);
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private String archive(String referenceNo, DocumentFormat format, byte[] bytes) {
        try {
            Path studioDir = Paths.get(storagePath).toAbsolutePath().normalize().resolve("studio");
            Files.createDirectories(studioDir);
            String safe = StringFormatUtil.sanitizeFilename(referenceNo, "document") + "." + format.extension();
            Path target = studioDir.resolve(safe).normalize();
            if (!target.startsWith(studioDir)) return null;
            Files.write(target, bytes);
            return target.toString();
        } catch (IOException ex) {
            return null;
        }
    }

    private byte[] loadArchived(GeneratedDocument doc) {
        if (doc.getArchivedFilePath() == null || doc.getArchivedFilePath().isBlank()) return null;
        try {
            Path path = Paths.get(doc.getArchivedFilePath()).toAbsolutePath().normalize();
            Path root = Paths.get(storagePath).toAbsolutePath().normalize().resolve("studio");
            if (!path.startsWith(root)) return null;
            return Files.exists(path) ? Files.readAllBytes(path) : null;
        } catch (IOException ex) {
            return null;
        }
    }

    private void audit(DocumentType type, Long id, String referenceNo, Long employeeId, String action) {
        auditService.logCurrent("STUDIO.DOCUMENT." + action, "GeneratedDocument", id,
                action + " " + type.code() + " ref=" + referenceNo + " employeeId=" + employeeId
                        + " format=" + type.defaultFormat());
        if (type.sensitive()) {
            auditService.logSensitiveAccess(actor(), "STUDIO_DOCUMENT", id, type.name(),
                    "Sensitive document " + action + ": " + referenceNo);
        }
    }

    private void checkScope(DocumentType type, Long employeeId) {
        if (employeeId == null) return;
        try {
            DataScope scope = dataScopeHelper.currentScope(type.permissionHint());
            if (scope != null && scope != DataScope.ALL
                    && !dataScopeHelper.canAccessEmployee(type.permissionHint(), employeeId)) {
                throw new AccessDeniedException("Data-scope access denied for employee #" + employeeId);
            }
        } catch (BusinessException ignored) {
        }
    }

    private DocumentFormat resolveFormat(DocumentType type, String format) {
        return format == null || format.isBlank() ? type.defaultFormat() : DocumentFormat.from(format);
    }

    private String nextReferenceNo(DocumentType type) {
        return type.code() + "-" + LocalDate.now().getYear() + "-" + HashUtil.secureAlphanumeric(8).toUpperCase(Locale.ROOT);
    }

    private String newToken(String referenceNo, DocumentType type) {
        return HashUtil.sha256Hex(referenceNo + "|" + type.name() + "|" + UUID.randomUUID() + "|" + System.nanoTime());
    }

    private String defaultFilename(DocumentType type, Long employeeId, DocumentFormat format) {
        String suffix = employeeId == null ? "" : "-" + employeeId;
        return StringFormatUtil.slugify(type.label()) + suffix + "." + format.extension();
    }

    private String actor() {
        try {
            return UserDetailsServiceImpl.current().getUsername();
        } catch (Exception ex) {
            return BaseEntity.currentActor();
        }
    }
}
