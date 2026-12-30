package com.hrms.request;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "hr_requests", indexes = {
        @Index(name = "idx_hr_request_employee", columnList = "employee_id"),
        @Index(name = "idx_hr_request_type", columnList = "request_type_id"),
        @Index(name = "idx_hr_request_status", columnList = "status"),
        @Index(name = "idx_hr_request_assigned", columnList = "assigned_to"),
        @Index(name = "idx_hr_request_due", columnList = "due_date")
})
@Getter
@Setter
public class HRRequest extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "request_type_id", nullable = false)
    private Long requestTypeId;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(nullable = false, length = 20)
    private String priority = "MEDIUM";

    @Column(name = "assigned_to")
    private Long assignedTo;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "resolution_notes", length = 2000)
    private String resolutionNotes;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "attachment_id")
    private Long attachmentId;
}
