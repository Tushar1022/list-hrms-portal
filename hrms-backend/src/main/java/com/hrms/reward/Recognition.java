package com.hrms.reward;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "recognitions", indexes = {
        @Index(name = "idx_recognition_nominee", columnList = "nominee_employee_id"),
        @Index(name = "idx_recognition_status", columnList = "status")
})
@Getter
@Setter
public class Recognition extends BaseEntity {
    private Long nominatorId;
    @Column(name = "nominee_employee_id", nullable = false)
    private Long nomineeEmployeeId;
    private Long categoryId;
    @Column(length = 2000)
    private String message;
    @Column(length = 30)
    private String visibility = "PUBLIC";
    @Column(length = 30)
    private String status = "PENDING";
    private LocalDateTime awardedAt;
}
