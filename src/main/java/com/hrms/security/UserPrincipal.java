package com.hrms.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Getter
public class UserPrincipal implements UserDetails {
    private final Long id;
    private final Long employeeId;
    private final String username;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final boolean active;
    private final Set<String> roles;
    private final Set<String> permissions;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(Long id, Long employeeId, String username, String email, String fullName,
                         String passwordHash, boolean active, Set<String> roles, Set<String> permissions) {
        this.id = id;
        this.employeeId = employeeId;
        this.username = username;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.active = active;
        this.roles = roles;
        this.permissions = permissions;
        this.authorities = permissions.stream().map(SimpleGrantedAuthority::new).toList();
    }

    public boolean hasPermission(String requiredCode) {
        return PermissionMatcher.hasPermission(permissions, requiredCode);
    }

    public boolean hasAnyPermission(String... requiredCodes) {
        for (String code : requiredCodes) {
            if (hasPermission(code)) return true;
        }
        return false;
    }

    public DataScope dataScopeFor(String permissionCode) {
        return PermissionMatcher.bestScope(permissions, permissionCode);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}
