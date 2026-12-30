package com.hrms.document;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "letter_templates", uniqueConstraints = {
        @UniqueConstraint(name = "uk_letter_template_code", columnNames = "code")
})
@Getter
@Setter
public class LetterTemplate extends BaseEntity {
    @Column(nullable = false, length = 60)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 40)
    private String category;

    @Lob
    @Column(nullable = false)
    private String bodyTemplate;
}
