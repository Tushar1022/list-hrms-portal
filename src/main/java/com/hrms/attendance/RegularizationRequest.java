package com.hrms.attendance;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "regularization_requests", indexes = {
        @Index(name = "idx_regularization_employee_date", columnList = "employee_id, attendance_date"),
        @Index(name = "idx_regularization_status", columnList = "status")
})
@Getter
@Setter
public class RegularizationRequest extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "requested_check_in")
    private LocalDateTime requestedCheckIn;

    @Column(name = "requested_check_out")
    private LocalDateTime requestedCheckOut;

    @Column(name = "requested_status", length = 30)
    private String requestedStatus;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approver_comments", length = 1000)
    private String approverComments;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;
}
