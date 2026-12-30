package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "designations", uniqueConstraints = @UniqueConstraint(name = "uk_designation_code", columnNames = "code"))
@Getter
@Setter
public class Designation extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 40)
    private String grade;

    @Column(length = 400)
    private String description;
}
