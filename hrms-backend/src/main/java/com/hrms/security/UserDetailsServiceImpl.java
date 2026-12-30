package com.hrms.security;

import com.hrms.common.BusinessException;
import com.hrms.rbac.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;

    public UserDetailsServiceImpl(UserAccountRepository userAccountRepository,
                                  UserRoleRepository userRoleRepository,
                                  RoleRepository roleRepository,
                                  RolePermissionRepository rolePermissionRepository,
                                  PermissionRepository permissionRepository) {
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount account = userAccountRepository.findByUsername(username)
                .or(() -> userAccountRepository.findByEmailIgnoreCase(username))
                .orElseThrow(() -> new UsernameNotFoundException("Account not found: " + username));

        Set<String> roles = new HashSet<>();
        Set<String> permissions = new HashSet<>();
        LocalDate today = LocalDate.now();

        for (UserRole userRole : userRoleRepository.findByUserId(account.getId())) {
            if (!userRole.isActive()) continue;
            if (userRole.getEffectiveFrom() != null && userRole.getEffectiveFrom().isAfter(today)) continue;
            if (userRole.getEffectiveTo() != null && userRole.getEffectiveTo().isBefore(today)) continue;
            Role role = roleRepository.findById(userRole.getRoleId()).orElse(null);
            if (role == null || !role.isActive()) continue;
            roles.add(role.getCode());
            for (RolePermission rp : rolePermissionRepository.findByRoleId(role.getId())) {
                Permission permission = permissionRepository.findById(rp.getPermissionId()).orElse(null);
                if (permission != null && permission.isActive()) {
                    permissions.add(permission.getCode());
                }
            }
        }

        return new UserPrincipal(account.getId(), account.getEmployeeId(), account.getUsername(),
                account.getEmail(), account.getFullName(), account.getPasswordHash(),
                account.isActive(), roles, permissions);
    }

    public static UserPrincipal current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        throw new BusinessException("No authenticated user in context");
    }

    public static boolean isAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal;
    }
}
