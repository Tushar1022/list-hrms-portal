package com.hrms.studio;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class StudioDocumentTemplateService {

    private final StudioDocumentTemplateRepository repo;
    private final AuditService auditService;

    public StudioDocumentTemplateService(StudioDocumentTemplateRepository repo, AuditService auditService) {
        this.repo = repo;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<StudioDocumentTemplate> list() {
        return repo.findAll().stream()
                .sorted(Comparator.comparing(StudioDocumentTemplate::getDocumentType)
                        .thenComparing(StudioDocumentTemplate::getCode))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudioDocumentTemplate get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StudioDocumentTemplate", id));
    }

    @Transactional(readOnly = true)
    public StudioDocumentTemplate activeFor(DocumentType type) {
        return repo.findByDocumentTypeAndActiveTrue(type).stream().findFirst().orElse(null);
    }

    @Transactional
    public StudioDocumentTemplate create(StudioDocumentTemplate input) {
        validate(input);
        if (repo.findByCode(input.getCode().trim()).isPresent()) {
            throw new BusinessException("Template code already exists: " + input.getCode());
        }
        StudioDocumentTemplate t = new StudioDocumentTemplate();
        copy(input, t);
        t.setVersion(1);
        StudioDocumentTemplate saved = repo.save(t);
        auditService.logCurrent("STUDIO.TEMPLATE.CREATE", "StudioDocumentTemplate", saved.getId(),
                "Created template " + saved.getCode() + " for " + saved.getDocumentType());
        return saved;
    }

    @Transactional
    public StudioDocumentTemplate update(Long id, StudioDocumentTemplate input) {
        StudioDocumentTemplate existing = get(id);
        validate(input);
        repo.findByCode(input.getCode().trim()).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new BusinessException("Template code already exists: " + input.getCode());
            }
        });
        copy(input, existing);
        existing.setVersion(existing.getVersion() + 1);
        StudioDocumentTemplate saved = repo.save(existing);
        auditService.logCurrent("STUDIO.TEMPLATE.UPDATE", "StudioDocumentTemplate", saved.getId(),
                "Updated template " + saved.getCode() + " to version " + saved.getVersion());
        return saved;
    }

    @Transactional
    public StudioDocumentTemplate deactivate(Long id) {
        StudioDocumentTemplate existing = get(id);
        existing.setActive(false);
        StudioDocumentTemplate saved = repo.save(existing);
        auditService.logCurrent("STUDIO.TEMPLATE.DEACTIVATE", "StudioDocumentTemplate", saved.getId(),
                "Deactivated template " + saved.getCode());
        return saved;
    }

    private void validate(StudioDocumentTemplate input) {
        if (input == null) throw new BusinessException("Template payload is required");
        if (input.getCode() == null || input.getCode().isBlank())
            throw new BusinessException("Template code is required");
        if (!input.getCode().trim().matches("[A-Za-z0-9_\\-]{3,60}"))
            throw new BusinessException("Template code must be 3-60 alphanumeric/underscore/hyphen characters");
        if (input.getName() == null || input.getName().isBlank())
            throw new BusinessException("Template name is required");
        if (input.getDocumentType() == null)
            throw new BusinessException("Document type is required");
        if (input.getBodyTemplate() == null || input.getBodyTemplate().isBlank())
            throw new BusinessException("Body template is required");
        if (input.getAccentColor() != null && !input.getAccentColor().matches("#[0-9A-Fa-f]{6}"))
            throw new BusinessException("Accent color must be a hex color such as #D97706");
    }

    private void copy(StudioDocumentTemplate src, StudioDocumentTemplate dst) {
        dst.setCode(src.getCode().trim());
        dst.setName(src.getName().trim());
        dst.setDocumentType(src.getDocumentType());
        dst.setSubject(src.getSubject());
        dst.setHeaderText(src.getHeaderText());
        dst.setBodyTemplate(src.getBodyTemplate());
        dst.setFooterText(src.getFooterText());
        dst.setShowLetterhead(src.isShowLetterhead());
        dst.setShowQrVerification(src.isShowQrVerification());
        dst.setShowSignature(src.isShowSignature());
        dst.setAccentColor(src.getAccentColor() == null || src.getAccentColor().isBlank()
                ? "#D97706" : src.getAccentColor().trim());
    }
}
