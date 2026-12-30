package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "salary_structure_components", indexes = {
        @Index(name = "idx_ssc_structure", columnList = "structure_id"),
        @Index(name = "idx_ssc_component", columnList = "component_id")
})
@Getter
@Setter
public class SalaryStructureComponent extends BaseEntity {

    @Column(name = "structure_id", nullable = false)
    private Long structureId;

    @Column(name = "component_id", nullable = false)
    private Long componentId;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(precision = 7, scale = 2)
    private BigDecimal percentage = BigDecimal.ZERO;

    @Column(name = "sort_order")
    private int sortOrder;
}
