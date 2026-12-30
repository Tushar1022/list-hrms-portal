package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "salary_structures", indexes = {
        @Index(name = "idx_salary_structure_code", columnList = "code", unique = true)
})
@Getter
@Setter
public class SalaryStructure extends BaseEntity {

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;
}
