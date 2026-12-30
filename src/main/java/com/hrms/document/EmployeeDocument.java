package com.hrms.document;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "employee_documents", indexes = {
        @Index(name = "idx_emp_doc_employee", columnList = "employee_id"),
        @Index(name = "idx_emp_doc_type", columnList = "document_type"),
        @Index(name = "idx_emp_doc_status", columnList = "verification_status")
})
@Getter
@Setter
public class EmployeeDocument extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "document_type", nullable = false, length = 80)
    private String documentType;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(name = "file_id", nullable = false)
    private Long fileId;

    private LocalDate expiryDate;

    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "PENDING";

    @Column(length = 120)
    private String verifiedBy;

    private LocalDateTime verifiedAt;

    @Column(length = 1000)
    private String remarks;
}
