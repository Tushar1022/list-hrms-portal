package com.hrms.document;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "letter_requests", indexes = {
        @Index(name = "idx_letter_req_employee", columnList = "employee_id"),
        @Index(name = "idx_letter_req_status", columnList = "status")
})
@Getter
@Setter
public class LetterRequest extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(length = 500)
    private String purpose;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(nullable = false)
    private LocalDate requestedDate = LocalDate.now();

    @Column(name = "generated_file_id")
    private Long generatedFileId;

    @Column(length = 1000)
    private String approverComments;
}
