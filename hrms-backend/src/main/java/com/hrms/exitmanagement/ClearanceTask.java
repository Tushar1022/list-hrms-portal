package com.hrms.exitmanagement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "clearance_tasks", indexes = @Index(name = "idx_clearance_exit", columnList = "exit_request_id"))
@Getter
@Setter
public class ClearanceTask extends BaseEntity {
    @Column(name = "exit_request_id", nullable = false)
    private Long exitRequestId;
    @Column(length = 120)
    private String departmentName;
    @Column(nullable = false, length = 200)
    private String taskName;
    @Column(length = 80)
    private String assigneeRole;
    @Column(length = 30)
    private String status = "PENDING";
    private Long clearedBy;
    private LocalDateTime clearedAt;
    @Column(length = 1000)
    private String remarks;
}
