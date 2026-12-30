package com.hrms.document;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.PageResponse;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class EmployeeDocumentService {

    private final EmployeeDocumentRepository repository;
    private final StoredFileRepository storedFileRepository;
    private final FileStorageService fileStorageService;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public EmployeeDocumentService(EmployeeDocumentRepository repository,
                                   StoredFileRepository storedFileRepository,
                                   FileStorageService fileStorageService,
                                   EmployeeRepository employeeRepository,
                                   UserAccountRepository userAccountRepository,
                                   NotificationService notificationService,
                                   AuditService auditService,
                                   DataScopeHelper dataScopeHelper) {
        this.repository = repository;
        this.storedFileRepository = storedFileRepository;
        this.fileStorageService = fileStorageService;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(String search, String status, Long employeeId,
                                                  int page, int size, String sortBy, String sortDir) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("DOCUMENT.VIEW.OWN");
        if (employeeId != null) {
            dataScopeHelper.verifyEmployeeAccess("DOCUMENT.VIEW.OWN", employeeId);
        }
        Specification<EmployeeDocument> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (employeeId != null) {
                predicates.add(cb.equal(root.get("employeeId"), employeeId));
            } else if (allowed != null) {
                if (allowed.isEmpty()) predicates.add(cb.disjunction());
                else predicates.add(root.get("employeeId").in(allowed));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("verificationStatus")), status.toUpperCase(Locale.ROOT)));
            }
            if (search != null && !search.isBlank()) {
                String like = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("documentType")), like),
                        cb.like(cb.lower(root.get("description")), like)));
            }
            predicates.add(cb.isTrue(root.get("active")));
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy));
        Page<EmployeeDocument> result = repository.findAll(spec, pageable);
        List<Map<String, Object>> rows = result.getContent().stream().map(this::enrich).toList();
        return new PageResponse<>(rows, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional
    public EmployeeDocument upload(Long employeeId, String documentType, String title, String description,
                                   LocalDate expiryDate, MultipartFile file) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long ownerId = employeeId != null ? employeeId : principal.getEmployeeId();
        if (ownerId == null) throw new BusinessException("employeeId is required");
        boolean own = principal.getEmployeeId() != null && principal.getEmployeeId().equals(ownerId);
        if (!own) {
            dataScopeHelper.verifyEmployeeAccess("DOCUMENT.UPLOAD", ownerId);
        }
        employeeRepository.findById(ownerId).orElseThrow(() -> new ResourceNotFoundException("Employee", ownerId));
        if (documentType == null || documentType.isBlank()) throw new BusinessException("documentType is required");
        if (title == null || title.isBlank()) throw new BusinessException("title is required");
        StoredFile stored = fileStorageService.store(file, "HR_DOCUMENT", ownerId);
        EmployeeDocument doc = new EmployeeDocument();
        doc.setEmployeeId(ownerId);
        doc.setDocumentType(documentType.trim().toUpperCase(Locale.ROOT));
        doc.setTitle(title.trim());
        doc.setDescription(description);
        doc.setFileId(stored.getId());
        doc.setExpiryDate(expiryDate);
        doc.setVerificationStatus("PENDING");
        EmployeeDocument saved = repository.save(doc);
        auditService.logCurrent("UPLOAD", "EMPLOYEE_DOCUMENT", saved.getId(), "Uploaded document for employee #" + ownerId);
        return saved;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Resource> download(Long id) {
        EmployeeDocument doc = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EmployeeDocument", id));
        dataScopeHelper.verifyEmployeeAccess("DOCUMENT.VIEW.OWN", doc.getEmployeeId());
        StoredFile meta = storedFileRepository.findById(doc.getFileId())
                .orElseThrow(() -> new ResourceNotFoundException("StoredFile", doc.getFileId()));
        Resource resource = fileStorageService.load(meta);
        auditService.logSensitiveAccess(UserDetailsServiceImpl.current().getUsername(), "EMPLOYEE_DOCUMENT", doc.getId(),
                "fileId,originalName,content", "Downloaded employee document #" + doc.getId());
        String safeDownloadName = meta.getOriginalName() == null ? "document"
                : meta.getOriginalName().replaceAll("[\\r\\n\"\\\\/]+", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeDownloadName + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(meta.getContentType()))
                .body(resource);
    }

    @Transactional
    public EmployeeDocument verify(Long id, String decision, String remarks) {
        EmployeeDocument doc = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EmployeeDocument", id));
        String normalized = decision == null ? "" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("VERIFIED", "REJECTED").contains(normalized)) {
            throw new BusinessException("decision must be VERIFIED or REJECTED");
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        doc.setVerificationStatus(normalized);
        doc.setRemarks(remarks);
        doc.setVerifiedBy(principal.getFullName() != null ? principal.getFullName() : principal.getUsername());
        doc.setVerifiedAt(LocalDateTime.now());
        EmployeeDocument saved = repository.save(doc);
        auditService.logStatus("VERIFY_" + normalized, "EMPLOYEE_DOCUMENT", id, "Document " + normalized.toLowerCase());
        userAccountRepository.findByEmployeeId(doc.getEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "DOCUMENT", "Document " + normalized.toLowerCase(),
                        "Your document '" + doc.getTitle() + "' was " + normalized.toLowerCase() + (remarks == null ? "" : ": " + remarks),
                        "/documents"));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> expiryReport(int days) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("DOCUMENT.VIEW.OWN");
        LocalDate today = LocalDate.now();
        LocalDate end = today.plusDays(Math.max(1, days));
        List<EmployeeDocument> docs = repository.findByActiveTrueAndExpiryDateBetweenOrderByExpiryDateAsc(today, end);
        List<EmployeeDocument> expired = repository.findByActiveTrueAndExpiryDateBeforeOrderByExpiryDateAsc(today.plusDays(1));
        List<EmployeeDocument> combined = new ArrayList<>();
        combined.addAll(expired);
        combined.addAll(docs);
        return combined.stream()
                .filter(d -> allowed == null || allowed.contains(d.getEmployeeId()))
                .map(this::enrich)
                .toList();
    }

    @Transactional
    public EmployeeDocument deactivate(Long id) {
        EmployeeDocument doc = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EmployeeDocument", id));
        dataScopeHelper.verifyEmployeeAccess("DOCUMENT.VIEW.OWN", doc.getEmployeeId());
        doc.setActive(false);
        auditService.logStatus("DEACTIVATE", "EMPLOYEE_DOCUMENT", id, "Deactivated employee document");
        return repository.save(doc);
    }

    @Transactional(readOnly = true)
    public EmployeeDocument get(Long id) {
        EmployeeDocument doc = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EmployeeDocument", id));
        dataScopeHelper.verifyEmployeeAccess("DOCUMENT.VIEW.OWN", doc.getEmployeeId());
        return doc;
    }

    private Map<String, Object> enrich(EmployeeDocument doc) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", doc.getId());
        map.put("employeeId", doc.getEmployeeId());
        employeeRepository.findById(doc.getEmployeeId()).ifPresent(e -> {
            map.put("employeeName", e.getFullName());
            map.put("employeeCode", e.getEmployeeCode());
        });
        map.put("documentType", doc.getDocumentType());
        map.put("title", doc.getTitle());
        map.put("description", doc.getDescription());
        map.put("fileId", doc.getFileId());
        storedFileRepository.findById(doc.getFileId()).ifPresent(f -> {
            map.put("fileName", f.getOriginalName());
            map.put("contentType", f.getContentType());
            map.put("size", f.getSize());
        });
        map.put("expiryDate", doc.getExpiryDate());
        map.put("verificationStatus", doc.getVerificationStatus());
        map.put("verifiedBy", doc.getVerifiedBy());
        map.put("verifiedAt", doc.getVerifiedAt());
        map.put("remarks", doc.getRemarks());
        map.put("createdAt", doc.getCreatedAt());
        map.put("active", doc.isActive());
        return map;
    }
}
