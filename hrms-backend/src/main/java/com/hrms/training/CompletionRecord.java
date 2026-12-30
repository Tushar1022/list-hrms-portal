package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "completion_records", indexes = {
        @Index(name = "idx_completion_course", columnList = "course_id"),
        @Index(name = "idx_completion_employee", columnList = "employee_id")
})
@Getter
@Setter
public class CompletionRecord extends BaseEntity {
    @Column(name = "course_id", nullable = false)
    private Long courseId;
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private LocalDateTime completedAt;
    private int score;
    @Column(length = 80)
    private String certificateNumber;
    @Column(length = 1000)
    private String remarks;
}
