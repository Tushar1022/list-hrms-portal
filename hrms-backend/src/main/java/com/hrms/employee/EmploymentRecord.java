package com.hrms.employee;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "employment_records", indexes = @Index(name = "idx_employment_record_employee", columnList = "employee_id"))
@Getter
@Setter
public class EmploymentRecord extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(length = 60)
    private String changeType;

    @Column(nullable = false)
    private LocalDate effectiveDate;

    private Long fromDepartmentId;
    private Long toDepartmentId;
    private Long fromDesignationId;
    private Long toDesignationId;
    private Long fromManagerId;
    private Long toManagerId;

    @Column(length = 40)
    private String fromStatus;

    @Column(length = 40)
    private String toStatus;

    @Column(length = 1000)
    private String remarks;

    @Column(length = 255)
    private String documentRef;
}
