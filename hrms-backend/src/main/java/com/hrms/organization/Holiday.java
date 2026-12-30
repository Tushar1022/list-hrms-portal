package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "holidays", indexes = @Index(name = "idx_holiday_date", columnList = "holiday_date"))
@Getter
@Setter
public class Holiday extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(length = 40)
    private String holidayType = "PUBLIC";

    @Column(name = "location_id")
    private Long locationId;

    private boolean optional;

    @Column(length = 400)
    private String description;
}
