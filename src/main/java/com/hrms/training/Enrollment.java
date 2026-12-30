package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "course_enrollments", indexes = {
        @Index(name = "idx_enrollment_course", columnList = "course_id"),
        @Index(name = "idx_enrollment_employee", columnList = "employee_id")
})
@Getter
@Setter
public class Enrollment extends BaseEntity {
    @Column(name = "course_id", nullable = false)
    private Long courseId;
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private LocalDateTime enrolledAt;
    @Column(length = 30)
    private String status = "ENROLLED";
}
