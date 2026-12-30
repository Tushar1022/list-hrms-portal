package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "departments", uniqueConstraints = @UniqueConstraint(name = "uk_department_code", columnNames = "code"),
        indexes = @Index(name = "idx_department_parent", columnList = "parent_id"))
@Getter
@Setter
public class Department extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 400)
    private String description;

    @Column(name = "head_employee_id")
    private Long headEmployeeId;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(length = 40)
    private String costCenter;
}
