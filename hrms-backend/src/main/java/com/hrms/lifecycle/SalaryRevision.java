package com.hrms.lifecycle;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "salary_revisions", indexes = @Index(name = "idx_salary_revision_employee", columnList = "employee_id"))
@Getter
@Setter
public class SalaryRevision extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "previous_salary", precision = 15, scale = 2)
    private BigDecimal previousSalary;

    @Column(name = "revised_salary", precision = 15, scale = 2)
    private BigDecimal revisedSalary;

    @Column(precision = 7, scale = 2)
    private BigDecimal percentage;

    @Column(length = 500)
    private String reason;

    private Long approvedBy;

    @Column(name = "approval_date")
    private LocalDate approvalDate;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";
}
