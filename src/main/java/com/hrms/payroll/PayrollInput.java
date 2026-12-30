package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "payroll_inputs", indexes = {
        @Index(name = "idx_payroll_input_period", columnList = "period_id"),
        @Index(name = "idx_payroll_input_employee", columnList = "employee_id"),
        @Index(name = "idx_payroll_input_component", columnList = "component_id")
})
@Getter
@Setter
public class PayrollInput extends BaseEntity {

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "component_id", nullable = false)
    private Long componentId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(length = 500)
    private String remarks;

    @Column(nullable = false, length = 30)
    private String source = "ADHOC";
}
