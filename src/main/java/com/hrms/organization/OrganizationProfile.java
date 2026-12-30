package com.hrms.organization;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "organization_profiles")
@Getter
@Setter
public class OrganizationProfile extends BaseEntity {
    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(length = 255)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String country;

    @Column(length = 20)
    private String pincode;

    @Column(length = 40)
    private String phone;

    @Column(length = 160)
    private String email;

    @Column(length = 200)
    private String website;

    @Column(length = 60)
    private String timezone = "Asia/Kolkata";

    @Column(length = 10)
    private String currency = "INR";

    private Integer fiscalYearStartMonth = 4;
}
