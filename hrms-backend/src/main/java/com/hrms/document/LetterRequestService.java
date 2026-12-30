package com.hrms.document;

import com.hrms.approval.ApprovalService;
import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.PageResponse;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.pdf.PdfGenerationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

@Service
public class LetterRequestService {

    private static final String DOC_TYPE = "LETTER";

    private final LetterRequestRepository repository;
    private final LetterTemplateRepository templateRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final StoredFileRepository storedFileRepository;
    private final ApprovalService approvalService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;
    private final PdfGenerationService pdfGenerationService;
    private final Path storageRoot;

    public LetterRequestService(LetterRequestRepository repository,
                                LetterTemplateRepository templateRepository,
                                EmployeeRepository employeeRepository,
                                UserAccountRepository userAccountRepository,
                                StoredFileRepository storedFileRepository,
                                ApprovalService approvalService,
                                NotificationService notificationService,
                                AuditService auditService,
                                DataScopeHelper dataScopeHelper,
                                PdfGenerationService pdfGenerationService,
                                @Value("${app.storage.path}") String storagePath) {
        this.repository = repository;
        this.templateRepository = templateRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.storedFileRepository = storedFileRepository;
        this.approvalService = approvalService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
        this.pdfGenerationService = pdfGenerationService;
        this.storageRoot = Paths.get(storagePath).toAbsolutePath().normalize();
    }

    @Transactional
    public LetterRequest create(LetterRequest request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        boolean own = principal.getEmployeeId() != null && principal.getEmployeeId().equals(employeeId);
        if (!own) dataScopeHelper.verifyEmployeeAccess("DOCUMENT.LETTER.REQUEST", employeeId);
        employeeRepository.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        templateRepository.findById(request.getTemplateId()).orElseThrow(() -> new ResourceNotFoundException("LetterTemplate", request.getTemplateId()));
        LetterRequest entity = new LetterRequest();
        entity.setEmployeeId(employeeId);
        entity.setTemplateId(request.getTemplateId());
        entity.setPurpose(request.getPurpose());
        entity.setStatus("PENDING");
        entity.setRequestedDate(LocalDate.now());
        LetterRequest saved = repository.save(entity);
        auditService.logCurrent("CREATE", "LETTER_REQUEST", saved.getId(), "Letter request submitted");
        approvalService.initiate(DOC_TYPE, saved.getId(), principal.getId(), "Letter request #" + saved.getId());
        userAccountRepository.findByEmployeeId(employeeId).ifPresent(u ->
                notificationService.notify(u.getId(), "DOCUMENT", "Letter request submitted",
                        "Your letter request #" + saved.getId() + " was submitted.", "/documents/letters"));
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(String search, String status, Long employeeId,
                                                  int page, int size, String sortBy, String sortDir) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("DOCUMENT.LETTER.REQUEST");
        Specification<LetterRequest> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (employeeId != null) {
                dataScopeHelper.verifyEmployeeAccess("DOCUMENT.LETTER.REQUEST", employeeId);
                predicates.add(cb.equal(root.get("employeeId"), employeeId));
            } else if (allowed != null) {
                if (allowed.isEmpty()) predicates.add(cb.disjunction());
                else predicates.add(root.get("employeeId").in(allowed));
            }
            if (status != null && !status.isBlank()) predicates.add(cb.equal(cb.upper(root.get("status")), status.toUpperCase(Locale.ROOT)));
            if (search != null && !search.isBlank()) {
                String like = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("purpose")), like));
            }
            predicates.add(cb.isTrue(root.get("active")));
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by("desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC,
                        sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy));
        Page<LetterRequest> result = repository.findAll(spec, pageable);
        List<Map<String, Object>> rows = result.getContent().stream().map(this::enrich).toList();
        return new PageResponse<>(rows, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional
    public LetterRequest decide(Long id, String decision, String comments) {
        LetterRequest req = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("LetterRequest", id));
        if (!"PENDING".equalsIgnoreCase(req.getStatus())) throw new BusinessException("Only pending requests can be decided");
        String result = approvalService.decide(DOC_TYPE, id, decision, comments, "DOCUMENT.LETTER.APPROVE");
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        if (Set.of("APPROVED", "REJECTED", "RETURNED").contains(normalized)) {
            req.setStatus(normalized);
            req.setApproverComments(comments);
            repository.save(req);
        } else {
            req.setApproverComments(comments);
            repository.save(req);
        }
        userAccountRepository.findByEmployeeId(req.getEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "DOCUMENT", "Letter request " + normalized.toLowerCase(),
                        "Your letter request #" + id + " was " + normalized.toLowerCase(), "/documents/letters"));
        return req;
    }

    @Transactional
    public LetterRequest generate(Long id) {
        LetterRequest req = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("LetterRequest", id));
        if (!"APPROVED".equalsIgnoreCase(req.getStatus())) throw new BusinessException("Only approved requests can be generated");
        LetterTemplate template = templateRepository.findById(req.getTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException("LetterTemplate", req.getTemplateId()));
        Employee employee = employeeRepository.findById(req.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", req.getEmployeeId()));
        String body = template.getBodyTemplate()
                .replace("{{employeeName}}", nullToEmpty(employee.getFullName()))
                .replace("{{employeeCode}}", nullToEmpty(employee.getEmployeeCode()))
                .replace("{{designation}}", nullToEmpty(employee.getEmploymentType()))
                .replace("{{date}}", LocalDate.now().toString())
                .replace("{{purpose}}", nullToEmpty(req.getPurpose()));
        byte[] pdfBytes = pdfGenerationService.renderLetterPdf(template.getName(), employee, body, "HR-LTR-" + req.getId());
        String storedName = "letter-" + req.getId() + ".pdf";
        try {
            Files.createDirectories(storageRoot);
            Path target = storageRoot.resolve(storedName).normalize();
            Files.write(target, pdfBytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ex) {
            throw new BusinessException("Could not generate letter PDF: " + ex.getMessage());
        }
        StoredFile meta = new StoredFile();
        meta.setOriginalName(storedName);
        meta.setStoredName(storedName);
        meta.setContentType("application/pdf");
        meta.setSize(pdfBytes.length);
        meta.setCategory("LETTER");
        meta.setOwnerEmployeeId(req.getEmployeeId());
        StoredFile savedFile = storedFileRepository.save(meta);
        req.setGeneratedFileId(savedFile.getId());
        req.setStatus("GENERATED");
        LetterRequest saved = repository.save(req);
        auditService.logCurrent("GENERATE", "LETTER_REQUEST", id, "Generated letter for request #" + id);
        userAccountRepository.findByEmployeeId(req.getEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "DOCUMENT", "Letter generated",
                        "Your letter request #" + id + " has been generated.", "/documents/letters"));
        return saved;
    }

    @Transactional(readOnly = true)
    public LetterRequest get(Long id) {
        LetterRequest req = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("LetterRequest", id));
        dataScopeHelper.verifyEmployeeAccess("DOCUMENT.LETTER.REQUEST", req.getEmployeeId());
        return req;
    }

    private Map<String, Object> enrich(LetterRequest req) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", req.getId());
        map.put("employeeId", req.getEmployeeId());
        employeeRepository.findById(req.getEmployeeId()).ifPresent(e -> {
            map.put("employeeName", e.getFullName());
            map.put("employeeCode", e.getEmployeeCode());
        });
        map.put("templateId", req.getTemplateId());
        templateRepository.findById(req.getTemplateId()).ifPresent(t -> {
            map.put("templateName", t.getName());
            map.put("templateCode", t.getCode());
        });
        map.put("purpose", req.getPurpose());
        map.put("status", req.getStatus());
        map.put("requestedDate", req.getRequestedDate());
        map.put("generatedFileId", req.getGeneratedFileId());
        map.put("approverComments", req.getApproverComments());
        map.put("createdAt", req.getCreatedAt());
        return map;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
