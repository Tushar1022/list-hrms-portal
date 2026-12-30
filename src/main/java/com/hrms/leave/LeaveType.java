package com.hrms.leave;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "leave_types", uniqueConstraints = {
        @UniqueConstraint(name = "uk_leave_type_code", columnNames = "code")
})
@Getter
@Setter
public class LeaveType extends BaseEntity {

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "max_days_per_year")
    private int maxDaysPerYear;

    @Column(name = "carry_forward_max_days")
    private int carryForwardMaxDays;

    @Column(name = "accrual_rate_per_month", precision = 6, scale = 2)
    private BigDecimal accrualRatePerMonth;

    @JsonProperty("isPaid")
    @Column(name = "is_paid")
    private boolean paid = true;

    @Column(name = "requires_approval")
    private boolean requiresApproval = true;

    private boolean encashable;

    @Column(name = "gender_restriction", length = 20)
    private String genderRestriction = "ANY";
}
