package com.hrms.studio;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "studio_generated_documents", uniqueConstraints = {
        @UniqueConstraint(name = "uk_studio_doc_reference", columnNames = "reference_no"),
        @UniqueConstraint(name = "uk_studio_doc_token", columnNames = "verification_token")
}, indexes = {
        @Index(name = "idx_studio_doc_employee", columnList = "employee_id"),
        @Index(name = "idx_studio_doc_type", columnList = "document_type"),
        @Index(name = "idx_studio_doc_generated_at", columnList = "generated_at")
})
@Getter
@Setter
public class GeneratedDocument extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 60)
    private DocumentType documentType;

    @Column(name = "reference_no", nullable = false, length = 60)
    private String referenceNo;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "employee_id")
    private Long employeeId;

    @Lob
    @Column(name = "payload_ref")
    private String payloadRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DocumentFormat format;

    @Column(name = "verification_token", nullable = false, length = 120)
    private String verificationToken;

    @Column(name = "sha256_checksum", nullable = false, length = 64)
    private String sha256Checksum;

    @Column(name = "file_size")
    private long fileSize;

    @Column(name = "generated_by", length = 120)
    private String generatedBy;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    @Column(name = "archived_file_path", length = 400)
    private String archivedFilePath;

    @Lob
    @Column(name = "metadata_json")
    private String metadataJson;
}
