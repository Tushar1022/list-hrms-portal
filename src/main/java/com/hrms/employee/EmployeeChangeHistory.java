package com.hrms.employee;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "employee_change_history", indexes = @Index(name = "idx_change_history_employee", columnList = "employee_id"))
@Getter
@Setter
public class EmployeeChangeHistory extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(nullable = false, length = 80)
    private String fieldName;

    @Column(length = 500)
    private String oldValue;

    @Column(length = 500)
    private String newValue;

    @Column(length = 500)
    private String reason;
}
