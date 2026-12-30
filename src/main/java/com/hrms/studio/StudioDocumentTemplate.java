package com.hrms.studio;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "studio_document_templates", uniqueConstraints = {
        @UniqueConstraint(name = "uk_studio_template_code", columnNames = "code")
})
@Getter
@Setter
public class StudioDocumentTemplate extends BaseEntity {

    @Column(nullable = false, length = 60)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 60)
    private DocumentType documentType;

    @Column(length = 255)
    private String subject;

    @Lob
    @Column(name = "header_text", columnDefinition = "LONGTEXT")
    private String headerText;

    @Lob
    @Column(name = "body_template", nullable = false, columnDefinition = "LONGTEXT")
    private String bodyTemplate;

    @Column(name = "footer_text", length = 1000)
    private String footerText;

    @Column(name = "show_letterhead")
    private boolean showLetterhead = true;

    @Column(name = "show_qr_verification")
    private boolean showQrVerification = true;

    @Column(name = "show_signature")
    private boolean showSignature = true;

    @Column(name = "accent_color", length = 20)
    private String accentColor = "#D97706";

    @Column(nullable = false)
    private int version = 1;
}
