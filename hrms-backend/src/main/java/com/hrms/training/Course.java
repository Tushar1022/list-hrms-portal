package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "courses", uniqueConstraints = @UniqueConstraint(name = "uk_course_code", columnNames = "code"))
@Getter
@Setter
public class Course extends BaseEntity {
    @Column(nullable = false, length = 60)
    private String code;
    @Column(nullable = false, length = 200)
    private String title;
    @Column(length = 2000)
    private String description;
    @Column(length = 80)
    private String category;
    private int durationHours;
    @Column(length = 30)
    private String mode;
    private boolean mandatory;
    private int passingScore;
    @Column(length = 30)
    private String status = "DRAFT";
}
