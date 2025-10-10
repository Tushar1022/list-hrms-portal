package com.grampanchayat.erp.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Entity
@Table(name = "complaint_categories")
public class ComplaintCategory {
    // Getters and Setters
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String description;
    private Integer slaDays = 7;
    private Boolean isActive = true;

    // Constructors
    public ComplaintCategory() {}

    public ComplaintCategory(String name, String description, Integer slaDays) {
        this.name = name;
        this.description = description;
        this.slaDays = slaDays;
    }

}