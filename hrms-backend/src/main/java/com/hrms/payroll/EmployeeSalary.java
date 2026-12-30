package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "employee_salaries", indexes = {
        @Index(name = "idx_employee_salary_employee", columnList = "employee_id"),
        @Index(name = "idx_employee_salary_structure", columnList = "structure_id"),
        @Index(name = "idx_employee_salary_status", columnList = "status")
})
@Getter
@Setter
public class EmployeeSalary extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "structure_id", nullable = false)
    private Long structureId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "gross_salary", precision = 14, scale = 2)
    private BigDecimal grossSalary;

    @Column(name = "bank_account_snapshot", length = 120)
    private String bankAccountSnapshot;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(length = 500)
    private String remarks;
}
