package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payroll_runs", indexes = {
        @Index(name = "idx_payroll_run_period", columnList = "period_id"),
        @Index(name = "idx_payroll_run_status", columnList = "status")
})
@Getter
@Setter
public class PayrollRun extends BaseEntity {

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "run_number", nullable = false)
    private int runNumber = 1;

    @Column(nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "total_gross", precision = 16, scale = 2)
    private BigDecimal totalGross = BigDecimal.ZERO;

    @Column(name = "total_deductions", precision = 16, scale = 2)
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(name = "total_net", precision = 16, scale = 2)
    private BigDecimal totalNet = BigDecimal.ZERO;

    @Column(name = "employee_count")
    private int employeeCount;

    @Column(name = "calculated_at")
    private LocalDateTime calculatedAt;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(length = 1000)
    private String notes;
}
