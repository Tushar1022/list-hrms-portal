package com.hrms.leave;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "leave_requests", indexes = {
        @Index(name = "idx_leave_request_employee_dates", columnList = "employee_id, start_date, end_date"),
        @Index(name = "idx_leave_request_status", columnList = "status"),
        @Index(name = "idx_leave_request_type", columnList = "leave_type_id")
})
@Getter
@Setter
public class  LeaveRequest extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal days;

    private boolean halfDay;

    @Column(name = "half_day_session", length = 20)
    private String halfDaySession;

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
