package com.hrms.leave;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "leave_policies", indexes = {
        @Index(name = "idx_leave_policy_type", columnList = "leave_type_id"),
        @Index(name = "idx_leave_policy_employment_type", columnList = "employment_type")
})
@Getter
@Setter
public class LeavePolicy extends BaseEntity {

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(name = "employment_type", length = 60)
    private String employmentType;

    @Column(name = "min_service_months")
    private int minServiceMonths;

    @Column(name = "advance_notice_days")
    private int advanceNoticeDays;

    @Column(name = "max_consecutive_days")
    private int maxConsecutiveDays;

    @Column(name = "allow_half_day")
    private boolean allowHalfDay;

    @Column(name = "allow_negative_balance")
    private boolean allowNegativeBalance;

    @Column(length = 1000)
    private String description;
}
