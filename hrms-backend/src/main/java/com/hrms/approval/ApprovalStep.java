package com.hrms.approval;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "approval_steps", uniqueConstraints = @UniqueConstraint(name = "uk_approval_step", columnNames = {"document_type", "step_order"}))
@Getter
@Setter
public class ApprovalStep extends BaseEntity {
    @Column(name = "document_type", nullable = false, length = 40)
    private String documentType;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(length = 80)
    private String stageName;

    @Column(name = "role_code", length = 80)
    private String roleCode;

    @Column(length = 120)
    private String permissionCode;

    @Column(length = 40)
    private String dataScope = "REPORTING_LINE";
}
