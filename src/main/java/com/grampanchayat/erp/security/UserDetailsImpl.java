package com.grampanchayat.erp.security;

import com.grampanchayat.erp.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class UserDetailsImpl implements UserDetails {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String aadhaarNumber;
    private String mobileNumber;
    private String email;

    @JsonIgnore
    private String password;

    private Collection<? extends GrantedAuthority> authorities;

    // Constructor
    public UserDetailsImpl(Long id, String aadhaarNumber, String mobileNumber,
                           String email, String password,
                           Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.aadhaarNumber = aadhaarNumber;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.password = password;
        this.authorities = authorities;
    }

    // Static method to build UserDetails from User entity
    public static UserDetailsImpl build(User user) {
        // Convert user roles to GrantedAuthority objects
        List<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getName().name()))
                .collect(Collectors.toList());

        return new UserDetailsImpl(
                user.getId(),
                user.getAadhaarNumber(),
                user.getMobileNumber(),
                user.getEmail(),
                user.getPassword(),
                authorities);
    }

    // Getters for custom fields
    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getAadhaarNumber() {
        return aadhaarNumber;
    }

    // UserDetails interface methods
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return aadhaarNumber; // Using Aadhaar number as username
    }

    @Override
    public boolean isAccountNonExpired() {
        return true; // You can add account expiration logic here if needed
    }

    @Override
    public boolean isAccountNonLocked() {
        User user = getCurrentUser(); // You need to implement this method
        return user != null && user.getIsActive(); // Check if user is active
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true; // You can add credentials expiration logic here if needed
    }

    @Override
    public boolean isEnabled() {
        User user = getCurrentUser(); // You need to implement this method
        return user != null && user.getIsVerified(); // Check if user is verified
    }

    // Helper method to get the current user (you might need to implement this differently)
    private User getCurrentUser() {
        // This is a simplified implementation
        // In a real scenario, you might want to fetch the user from the database
        // or maintain a cache. For now, we'll return a dummy implementation.
        // You should replace this with actual user retrieval logic.
        return null; // Placeholder - implement based on your needs
    }

    // Override equals and hashCode for proper comparison
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        UserDetailsImpl user = (UserDetailsImpl) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    // toString method for debugging
    @Override
    public String toString() {
        return "UserDetailsImpl{" +
                "id=" + id +
                ", aadhaarNumber='" + aadhaarNumber + '\'' +
                ", mobileNumber='" + mobileNumber + '\'' +
                ", email='" + email + '\'' +
                ", authorities=" + authorities +
                '}';
    }

    // Builder pattern for easier object creation (optional)
    public static class Builder {
        private Long id;
        private String aadhaarNumber;
        private String mobileNumber;
        private String email;
        private String password;
        private Collection<? extends GrantedAuthority> authorities;

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder aadhaarNumber(String aadhaarNumber) {
            this.aadhaarNumber = aadhaarNumber;
            return this;
        }

        public Builder mobileNumber(String mobileNumber) {
            this.mobileNumber = mobileNumber;
            return this;
        }

        public Builder email(String email) {
            this.email = email;
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder authorities(Collection<? extends GrantedAuthority> authorities) {
            this.authorities = authorities;
            return this;
        }

        public UserDetailsImpl build() {
            return new UserDetailsImpl(id, aadhaarNumber, mobileNumber, email, password, authorities);
        }
    }

    // Static method to create builder
    public static Builder builder() {
        return new Builder();
    }
}