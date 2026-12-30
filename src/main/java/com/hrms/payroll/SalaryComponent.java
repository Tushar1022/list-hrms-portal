package com.hrms.payroll;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "salary_components", indexes = {
        @Index(name = "idx_salary_component_code", columnList = "code", unique = true),
        @Index(name = "idx_salary_component_type", columnList = "type")
})
@Getter
@Setter
public class SalaryComponent extends BaseEntity {

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 20)
    private String type = "EARNING";

    @Column(name = "calculation_type", nullable = false, length = 20)
    private String calculationType = "FLAT";

    @Column(name = "default_value", precision = 14, scale = 2)
    private BigDecimal defaultValue = BigDecimal.ZERO;

    @JsonProperty("isStatutory")
    @JsonAlias("statutory")
    @Column(name = "is_statutory")
    private boolean statutory;

    @Column(nullable = false)
    private boolean taxable = true;

    @Column(length = 500)
    private String description;
}
