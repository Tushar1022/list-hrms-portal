package com.hrms.reimbursement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "reimbursement_payments", indexes = {
        @Index(name = "idx_reimbursement_payment_claim", columnList = "claim_id"),
        @Index(name = "idx_reimbursement_payment_employee", columnList = "employee_id"),
        @Index(name = "idx_reimbursement_payment_date", columnList = "payment_date")
})
@Getter
@Setter
public class ReimbursementPayment extends BaseEntity {

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "payment_mode", length = 30)
    private String paymentMode;

    @Column(name = "reference_number", length = 120)
    private String referenceNumber;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(length = 500)
    private String remarks;
}
