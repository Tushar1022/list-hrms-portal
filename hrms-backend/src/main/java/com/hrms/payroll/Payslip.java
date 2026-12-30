package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payslips", indexes = {
        @Index(name = "idx_payslip_employee", columnList = "employee_id"),
        @Index(name = "idx_payslip_run", columnList = "run_id"),
        @Index(name = "idx_payslip_period", columnList = "period_year, period_month")
})
@Getter
@Setter
public class Payslip extends BaseEntity {

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "payroll_line_id", nullable = false)
    private Long payrollLineId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "period_year", nullable = false)
    private int periodYear;

    @Column(name = "period_month", nullable = false)
    private int periodMonth;

    @Column(name = "gross_amount", precision = 14, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal earnings = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column(name = "net_amount", precision = 14, scale = 2)
    private BigDecimal netAmount = BigDecimal.ZERO;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    @Column(nullable = false)
    private boolean published = true;

    @Column(name = "download_count")
    private int downloadCount;
}
