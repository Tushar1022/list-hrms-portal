package com.hrms.payroll;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payroll_periods", uniqueConstraints = {
        @UniqueConstraint(name = "uk_payroll_period_year_month", columnNames = {"year", "month"})
}, indexes = {
        @Index(name = "idx_payroll_period_status", columnList = "status")
})
@Getter
@Setter
public class PayrollPeriod extends BaseEntity {

    private int year;

    private int month;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "opened_by")
    private Long openedBy;

    @Column(name = "finalized_at")
    private LocalDateTime finalizedAt;
}
