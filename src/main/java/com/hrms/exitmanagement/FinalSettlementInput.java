package com.hrms.exitmanagement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "final_settlements", indexes = @Index(name = "idx_settlement_exit", columnList = "exit_request_id"))
@Getter
@Setter
public class FinalSettlementInput extends BaseEntity {
    @Column(name = "exit_request_id", nullable = false)
    private Long exitRequestId;
    @Column(precision = 15, scale = 2)
    private BigDecimal pendingLeaveEncashment = BigDecimal.ZERO;
    @Column(precision = 15, scale = 2)
    private BigDecimal bonusAmount = BigDecimal.ZERO;
    @Column(precision = 15, scale = 2)
    private BigDecimal deductions = BigDecimal.ZERO;
    @Column(precision = 15, scale = 2)
    private BigDecimal netAmount = BigDecimal.ZERO;
    @Column(length = 30)
    private String status = "DRAFT";
    @Column(length = 1000)
    private String remarks;
}
