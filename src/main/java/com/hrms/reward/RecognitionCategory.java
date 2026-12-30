package com.hrms.reward;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "recognition_categories", uniqueConstraints = @UniqueConstraint(name = "uk_recognition_category_code", columnNames = "code"))
@Getter
@Setter
public class RecognitionCategory extends BaseEntity {
    @Column(nullable = false, length = 60)
    private String code;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(length = 500)
    private String description;
    private int points;
}
