package com.hrms.schedule;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "shift_change_requests", indexes = {
        @Index(name = "idx_shift_change_employee_date", columnList = "employee_id, effective_date"),
        @Index(name = "idx_shift_change_status", columnList = "status"),
        @Index(name = "idx_shift_change_to_shift", columnList = "to_shift_id")
})
@Getter
@Setter
public class ShiftChangeRequest extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "from_shift_id")
    private Long fromShiftId;

    @Column(name = "to_shift_id", nullable = false)
    private Long toShiftId;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(length = 1000)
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
