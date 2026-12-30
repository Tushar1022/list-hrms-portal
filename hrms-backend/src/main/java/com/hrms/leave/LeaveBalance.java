package com.hrms.leave;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "leave_balances", uniqueConstraints = {
        @UniqueConstraint(name = "uk_leave_balance_employee_type_year",
                columnNames = {"employee_id", "leave_type_id", "year"})
}, indexes = {
        @Index(name = "idx_leave_balance_employee", columnList = "employee_id"),
        @Index(name = "idx_leave_balance_year", columnList = "year")
})
@Getter
@Setter
public class LeaveBalance extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(nullable = false)
    private int year;

    @Column(precision = 8, scale = 2)
    private BigDecimal entitlement = BigDecimal.ZERO;

    @Column(precision = 8, scale = 2)
    private BigDecimal accrued = BigDecimal.ZERO;

    @Column(precision = 8, scale = 2)
    private BigDecimal used = BigDecimal.ZERO;

    @Column(precision = 8, scale = 2)
    private BigDecimal pending = BigDecimal.ZERO;

    @Column(name = "carried_forward", precision = 8, scale = 2)
    private BigDecimal carriedForward = BigDecimal.ZERO;

    @Column(precision = 8, scale = 2)
    private BigDecimal adjusted = BigDecimal.ZERO;
}
