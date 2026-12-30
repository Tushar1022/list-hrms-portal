package com.hrms.reimbursement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "expense_categories", indexes = {
        @Index(name = "idx_expense_category_code", columnList = "code", unique = true)
})
@Getter
@Setter
public class ExpenseCategory extends BaseEntity {

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "requires_receipt")
    private boolean requiresReceipt = true;

    @Column(name = "max_amount", precision = 14, scale = 2)
    private BigDecimal maxAmount;
}
