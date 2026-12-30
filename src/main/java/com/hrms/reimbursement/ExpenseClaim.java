package com.hrms.reimbursement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "expense_claims", uniqueConstraints = {
        @UniqueConstraint(name = "uk_expense_claim_number", columnNames = {"claim_number"})
}, indexes = {
        @Index(name = "idx_expense_claim_employee", columnList = "employee_id"),
        @Index(name = "idx_expense_claim_status", columnList = "status"),
        @Index(name = "idx_expense_claim_date", columnList = "claim_date"),
        @Index(name = "idx_expense_claim_category", columnList = "category_id")
})
@Getter
@Setter
public class ExpenseClaim extends BaseEntity {

    @Column(name = "claim_number", nullable = false, unique = true, length = 40)
    private String claimNumber;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 1000)
    private String purpose;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "claim_date", nullable = false)
    private LocalDate claimDate;

    @Column(name = "payment_mode", length = 30)
    private String paymentMode = "REIMBURSEMENT";

    @Column(nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "manager_approved_by")
    private Long managerApprovedBy;

    @Column(name = "manager_approved_at")
    private LocalDateTime managerApprovedAt;

    @Column(name = "finance_verified_by")
    private Long financeVerifiedBy;

    @Column(name = "finance_verified_at")
    private LocalDateTime financeVerifiedAt;

    @Column(name = "payment_reference", length = 120)
    private String paymentReference;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;
}
