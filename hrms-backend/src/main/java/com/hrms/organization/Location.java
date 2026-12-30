package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "locations", uniqueConstraints = @UniqueConstraint(name = "uk_location_code", columnNames = "code"))
@Getter
@Setter
public class Location extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 255)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String country;

    @Column(length = 60)
    private String timezone;
}
