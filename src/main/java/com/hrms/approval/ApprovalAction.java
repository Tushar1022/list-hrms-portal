package com.hrms.approval;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "approval_actions", indexes = {
        @Index(name = "idx_approval_doc", columnList = "document_type, document_id"),
        @Index(name = "idx_approval_approver", columnList = "approver_id"),
        @Index(name = "idx_approval_decision", columnList = "decision")
})
@Getter
@Setter
public class ApprovalAction extends BaseEntity {
    @Column(name = "document_type", nullable = false, length = 40)
    private String documentType;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(length = 80)
    private String stageName;

    @Column(name = "requester_id")
    private Long requesterId;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(length = 120)
    private String approverName;

    @Column(nullable = false, length = 20)
    private String decision;

    @Column(length = 1000)
    private String comments;

    @Column(length = 200)
    private String title;
}
