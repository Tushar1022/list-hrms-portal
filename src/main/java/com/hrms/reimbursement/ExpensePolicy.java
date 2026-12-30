package com.hrms.reimbursement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "expense_policies", indexes = {
        @Index(name = "idx_expense_policy_category", columnList = "category_id"),
        @Index(name = "idx_expense_policy_effective", columnList = "effective_from")
})
@Getter
@Setter
public class ExpensePolicy extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "max_claim_amount", precision = 14, scale = 2)
    private BigDecimal maxClaimAmount;

    @Column(name = "max_per_line_amount", precision = 14, scale = 2)
    private BigDecimal maxPerLineAmount;

    @Column(name = "receipt_required")
    private boolean receiptRequired = true;

    @Column(name = "approval_note", length = 500)
    private String approvalNote;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;
}
