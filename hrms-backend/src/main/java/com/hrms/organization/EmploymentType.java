package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "employment_types", uniqueConstraints = @UniqueConstraint(name = "uk_employment_type_code", columnNames = "code"))
@Getter
@Setter
public class EmploymentType extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 400)
    private String description;
}
