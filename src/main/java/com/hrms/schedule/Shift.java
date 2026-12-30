package com.hrms.schedule;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "shifts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_shift_code", columnNames = "code")
})
@Getter
@Setter
public class Shift extends BaseEntity {

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "start_time", nullable = false, length = 10)
    private String startTime;

    @Column(name = "end_time", nullable = false, length = 10)
    private String endTime;

    @Column(name = "working_hours", precision = 6, scale = 2)
    private BigDecimal workingHours;

    @JsonProperty("isNightShift")
    @Column(name = "is_night_shift")
    private boolean nightShift;

    @Column(length = 500)
    private String description;
}
