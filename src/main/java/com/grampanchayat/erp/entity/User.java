package com.grampanchayat.erp.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@Data
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 12)
    private String aadhaarNumber;

    @Column(nullable = false, length = 10)
    private String mobileNumber;

    private String email;
    private String password;
    private String fullName;
    private LocalDate dateOfBirth;
    private String gender;
    private String address;

    @ManyToOne
    @JoinColumn(name = "village_id")
    private Village village;

    private Boolean isVerified = false;
    private Boolean isActive = true;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
    @Column(name = "hash_Password")
    private String passwordHash;

    public User(Long id, String aadhaarNumber, String mobileNumber, String email, String password, String fullName, LocalDate dateOfBirth, String gender, String address, Village village, Boolean isVerified, Boolean isActive, Set<Role> roles, LocalDateTime createdAt, LocalDateTime updatedAt, String passwordHash) {
        this.id = id;
        this.aadhaarNumber = aadhaarNumber;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.address = address;
        this.village = village;
        this.isVerified = isVerified;
        this.isActive = isActive;
        this.roles = roles;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.passwordHash = passwordHash;
    }

    public User(String aadhaarNumber, String mobileNumber, String fullName, String password) {
    }

    public User() {

    }
}