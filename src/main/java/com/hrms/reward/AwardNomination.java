package com.hrms.reward;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "award_nominations", indexes = @Index(name = "idx_nomination_recognition", columnList = "recognition_id"))
@Getter
@Setter
public class AwardNomination extends BaseEntity {
    private Long recognitionId;
    @Column(name = "nominee_employee_id", nullable = false)
    private Long nomineeEmployeeId;
    private int nominationMonth;
    private int nominationYear;
    @Column(length = 2000)
    private String reason;
    @Column(length = 30)
    private String status = "NOMINATED";
    private Long approverId;
    @Column(length = 1000)
    private String decisionComments;
}
