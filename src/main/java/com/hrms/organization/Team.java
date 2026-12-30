package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "teams", uniqueConstraints = @UniqueConstraint(name = "uk_team_code", columnNames = "code"),
        indexes = @Index(name = "idx_team_department", columnList = "department_id"))
@Getter
@Setter
public class Team extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "manager_employee_id")
    private Long managerEmployeeId;

    @Column(length = 400)
    private String description;
}
