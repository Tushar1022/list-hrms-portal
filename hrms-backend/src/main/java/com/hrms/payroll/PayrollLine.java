package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "payroll_lines", indexes = {
        @Index(name = "idx_payroll_line_run", columnList = "run_id"),
        @Index(name = "idx_payroll_line_employee", columnList = "employee_id")
})
@Getter
@Setter
public class PayrollLine extends BaseEntity {

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "gross_amount", precision = 14, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal earnings = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2)
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column(name = "net_amount", precision = 14, scale = 2)
    private BigDecimal netAmount = BigDecimal.ZERO;

    @Column(name = "working_days")
    private int workingDays;

    @Column(name = "paid_days")
    private int paidDays;

    @Column(name = "loss_of_pay", precision = 14, scale = 2)
    private BigDecimal lossOfPay = BigDecimal.ZERO;

    @Column(name = "component_breakdown", columnDefinition = "TEXT")
    private String componentBreakdown;
}
