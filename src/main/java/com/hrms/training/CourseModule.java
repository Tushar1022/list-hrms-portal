package com.hrms.training;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "course_modules", indexes = @Index(name = "idx_course_module_course", columnList = "course_id"))
@Getter
@Setter
public class CourseModule extends BaseEntity {
    @Column(name = "course_id", nullable = false)
    private Long courseId;
    @Column(nullable = false, length = 200)
    private String title;
    private int sortOrder;
    @Column(length = 4000)
    private String contentText;
    @Column(length = 500)
    private String contentUrl;
    private Long materialFileId;
}
