package com.hrms.reimbursement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "expense_lines", indexes = {
        @Index(name = "idx_expense_line_claim", columnList = "claim_id")
})
@Getter
@Setter
public class ExpenseLine extends BaseEntity {

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "receipt_file_id")
    private Long receiptFileId;
}
