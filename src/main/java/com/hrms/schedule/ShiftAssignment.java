package com.hrms.schedule;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "shift_assignments", indexes = {
        @Index(name = "idx_shift_assignment_employee", columnList = "employee_id, effective_date"),
        @Index(name = "idx_shift_assignment_shift", columnList = "shift_id"),
        @Index(name = "idx_shift_assignment_status", columnList = "status")
})
@Getter
@Setter
public class ShiftAssignment extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "assigned_by")
    private Long assignedBy;

    @Column(length = 500)
    private String remarks;
}
