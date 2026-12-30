package com.hrms.leave;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "leave_ledger", indexes = {
        @Index(name = "idx_leave_ledger_employee_type_year", columnList = "employee_id, leave_type_id, year"),
        @Index(name = "idx_leave_ledger_date", columnList = "transaction_date")
})
@Getter
@Setter
public class LeaveLedger extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(nullable = false)
    private int year;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(name = "transaction_type", nullable = false, length = 30)
    private String transactionType;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal days;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(length = 500)
    private String remarks;
}
