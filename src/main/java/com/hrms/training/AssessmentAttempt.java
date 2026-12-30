package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "assessment_attempts", indexes = {
        @Index(name = "idx_attempt_assessment", columnList = "assessment_id"),
        @Index(name = "idx_attempt_employee", columnList = "employee_id")
})
@Getter
@Setter
public class AssessmentAttempt extends BaseEntity {
    @Column(name = "assessment_id", nullable = false)
    private Long assessmentId;
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private int score;
    private boolean passed;
    private LocalDateTime attemptedAt;
}
