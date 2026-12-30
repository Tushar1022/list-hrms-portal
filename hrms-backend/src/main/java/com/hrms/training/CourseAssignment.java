package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "course_assignments", indexes = {
        @Index(name = "idx_course_assignment_course", columnList = "course_id"),
        @Index(name = "idx_course_assignment_employee", columnList = "employee_id")
})
@Getter
@Setter
public class CourseAssignment extends BaseEntity {
    @Column(name = "course_id", nullable = false)
    private Long courseId;
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private LocalDate assignedDate;
    private LocalDate dueDate;
    @Column(length = 30)
    private String status = "ASSIGNED";
    private Long assignedBy;
}
