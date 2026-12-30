package com.hrms.lifecycle;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "onboarding_tasks", indexes = @Index(name = "idx_onboarding_task_employee", columnList = "employee_id"))
@Getter
@Setter
public class OnboardingTask extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "task_name", nullable = false, length = 160)
    private String taskName;

    @Column(length = 1000)
    private String description;

    @Column(name = "assignee_role", length = 60)
    private String assigneeRole;

    private LocalDate dueDate;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    private LocalDateTime completedAt;

    private Long completedBy;

    @Column(length = 500)
    private String remarks;
}
