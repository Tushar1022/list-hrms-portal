package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "assessments", indexes = @Index(name = "idx_assessment_course", columnList = "course_id"))
@Getter
@Setter
public class Assessment extends BaseEntity {
    @Column(name = "course_id", nullable = false)
    private Long courseId;
    @Column(nullable = false, length = 200)
    private String title;
    private int passScore;
    private int totalMarks;
}
