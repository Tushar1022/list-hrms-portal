package com.hrms.rbac;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.PageResponse;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.DataScope;
import com.hrms.security.PermissionMatcher;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RbacService {

    private final UserAccountRepository userAccountRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public RbacService(UserAccountRepository userAccountRepository,
                       RoleRepository roleRepository,
                       PermissionRepository permissionRepository,
                       RolePermissionRepository rolePermissionRepository,
                       UserRoleRepository userRoleRepository,
                       PasswordEncoder passwordEncoder,
                       AuditService auditService) {
        this.userAccountRepository = userAccountRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Permission> permissionCatalog() {
        return permissionRepository.findAllByOrderByModuleAscCodeAsc();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> rolePermissions(Long roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleId));
        List<Long> ids = rolePermissionRepository.findByRoleId(roleId).stream()
                .map(RolePermission::getPermissionId).toList();
        return Map.of("role", role, "permissionIds", ids);
    }

    @Transactional
    public void assignRolePermissions(Long roleId, List<Long> permissionIds) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleId));
        if (role.isSystemRole() && permissionIds.isEmpty()) {
            throw new BusinessException("System roles must retain at least one permission");
        }
        rolePermissionRepository.deleteByRoleId(roleId);
        Set<Long> unique = new LinkedHashSet<>(permissionIds == null ? List.of() : permissionIds);
        for (Long id : unique) {
            if (!permissionRepository.existsById(id)) throw new BusinessException("Unknown permission id: " + id);
            RolePermission rp = new RolePermission();
            rp.setRoleId(roleId);
            rp.setPermissionId(id);
            rolePermissionRepository.save(rp);
        }
        auditService.logCurrent("ACCESS.ROLE_PERMISSIONS_UPDATED", "Role", roleId,
                "Assigned " + unique.size() + " permissions to " + role.getCode());
    }

    @Transactional
    public Role cloneRole(Long roleId, String newCode, String newName) {
        Role source = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleId));
        if (roleRepository.findByCode(newCode).isPresent()) throw new BusinessException("Role code already exists");
        Role copy = new Role();
        copy.setCode(newCode);
        copy.setName(newName);
        copy.setDescription(source.getDescription());
        copy.setSystemRole(false);
        Role saved = roleRepository.save(copy);
        for (RolePermission rp : rolePermissionRepository.findByRoleId(roleId)) {
            RolePermission c = new RolePermission();
            c.setRoleId(saved.getId());
            c.setPermissionId(rp.getPermissionId());
            rolePermissionRepository.save(c);
        }
        auditService.logCurrent("ACCESS.ROLE_CLONED", "Role", saved.getId(), "Cloned from " + source.getCode());
        return saved;
    }

    @Transactional
    public UserAccount createUser(Map<String, Object> body) {
        String username = str(body, "username");
        String email = str(body, "email");
        if (username == null || email == null) throw new BusinessException("Username and email are required");
        if (userAccountRepository.existsByUsername(username)) throw new BusinessException("Username already exists");
        if (userAccountRepository.existsByEmailIgnoreCase(email)) throw new BusinessException("Email already exists");
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setEmail(email);
        account.setFullName(str(body, "fullName"));
        account.setMobile(str(body, "mobile"));
        String rawPassword = str(body, "password");
        if (rawPassword == null || rawPassword.length() < 8) {
            rawPassword = "Welcome@" + java.util.UUID.randomUUID().toString().substring(0, 6);
        }
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setPasswordChangeRequired(true);
        if (body.get("employeeId") != null) account.setEmployeeId(Long.valueOf(body.get("employeeId").toString()));
        account.setMfaEnabled(Boolean.TRUE.equals(body.get("mfaEnabled")));
        UserAccount saved = userAccountRepository.save(account);
        assignUserRoles(saved.getId(), toLongList(body.get("roleIds")));
        auditService.logCurrent("ACCESS.USER_CREATED", "UserAccount", saved.getId(), "Created account " + username);
        return saved;
    }

    @Transactional
    public UserAccount updateUser(Long id, Map<String, Object> body) {
        UserAccount account = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserAccount", id));
        if (body.containsKey("fullName")) account.setFullName(str(body, "fullName"));
        if (body.containsKey("mobile")) account.setMobile(str(body, "mobile"));
        if (body.containsKey("email")) account.setEmail(str(body, "email"));
        if (body.containsKey("employeeId")) {
            account.setEmployeeId(body.get("employeeId") == null ? null : Long.valueOf(body.get("employeeId").toString()));
        }
        if (body.containsKey("mfaEnabled")) account.setMfaEnabled(Boolean.TRUE.equals(body.get("mfaEnabled")));
        if (body.containsKey("active")) account.setActive(Boolean.TRUE.equals(body.get("active")));
        UserAccount saved = userAccountRepository.save(account);
        if (body.containsKey("roles")) assignUserRoles(id, toLongList(body.get("roles")));
        auditService.logCurrent("ACCESS.USER_UPDATED", "UserAccount", id, "Updated account " + account.getUsername());
        return saved;
    }

    @Transactional
    public UserAccount resetAccess(Long id) {
        UserAccount account = userAccountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserAccount", id));
        String temp = "Reset@" + UUID.randomUUID().toString().substring(0, 6);
        account.setPasswordHash(passwordEncoder.encode(temp));
        account.setPasswordChangeRequired(true);
        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        UserAccount saved = userAccountRepository.save(account);
        auditService.logCurrent("ACCESS.USER_RESET", "UserAccount", id, "Reset access for " + account.getUsername());
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> userRoles(Long userId) {
        return Map.of("userId", userId, "roles", userRoleRepository.findByUserId(userId));
    }

    @Transactional
    public void assignUserRoles(Long userId, List<Long> roleIds) {
        if (!userAccountRepository.existsById(userId)) throw new ResourceNotFoundException("UserAccount", userId);
        userRoleRepository.deleteByUserId(userId);
        LocalDate from = LocalDate.now();
        for (Long roleId : new LinkedHashSet<>(roleIds == null ? List.of() : roleIds)) {
            if (!roleRepository.existsById(roleId)) throw new BusinessException("Unknown role id: " + roleId);
            UserRole ur = new UserRole();
            ur.setUserId(userId);
            ur.setRoleId(roleId);
            ur.setEffectiveFrom(from);
            userRoleRepository.save(ur);
        }
        auditService.logCurrent("ACCESS.USER_ROLES_UPDATED", "UserAccount", userId,
                "Assigned roles " + roleIds);
    }

    @Transactional
    public UserRole addUserRole(Long userId, Long roleId, LocalDate effectiveFrom, LocalDate effectiveTo) {
        if (!userAccountRepository.existsById(userId)) throw new ResourceNotFoundException("UserAccount", userId);
        if (!roleRepository.existsById(roleId)) throw new ResourceNotFoundException("Role", roleId);
        UserRole ur = userRoleRepository.findByUserIdAndRoleId(userId, roleId).orElseGet(UserRole::new);
        ur.setUserId(userId);
        ur.setRoleId(roleId);
        ur.setEffectiveFrom(effectiveFrom);
        ur.setEffectiveTo(effectiveTo);
        ur.setActive(true);
        UserRole saved = userRoleRepository.save(ur);
        auditService.logCurrent("ACCESS.USER_ROLE_ASSIGNED", "UserAccount", userId, "Assigned role " + roleId);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> accessReview() {
        Set<Long> sensitivePermissionIds = permissionRepository.findAll().stream()
                .filter(Permission::isSensitive).map(Permission::getId).collect(Collectors.toSet());
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserAccount account : userAccountRepository.findAll()) {
            Set<String> permissions = new HashSet<>();
            List<String> roleNames = new ArrayList<>();
            for (UserRole ur : userRoleRepository.findByUserId(account.getId())) {
                if (!ur.isActive()) continue;
                roleRepository.findById(ur.getRoleId()).ifPresent(role -> {
                    if (role.isActive()) roleNames.add(role.getCode());
                });
                for (RolePermission rp : rolePermissionRepository.findByRoleId(ur.getRoleId())) {
                    if (rp.isActive() && sensitivePermissionIds.contains(rp.getPermissionId())) {
                        permissionRepository.findById(rp.getPermissionId())
                                .ifPresent(p -> permissions.add(p.getCode()));
                    }
                }
            }
            if (!permissions.isEmpty()) {
                result.add(Map.of("userId", account.getId(), "username", account.getUsername(),
                        "fullName", account.getFullName() == null ? "" : account.getFullName(),
                        "email", account.getEmail(), "active", account.isActive(),
                        "roles", roleNames, "sensitivePermissions", permissions.stream().sorted().toList()));
            }
        }
        return result;
    }

    public DataScope bestScopedPermission(Set<String> codes, String basePermission) {
        return PermissionMatcher.bestScope(codes, basePermission);
    }

    private static String str(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? null : val.toString().trim();
    }

    private static List<Long> toLongList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        return list.stream().filter(Objects::nonNull).map(v -> Long.valueOf(v.toString())).toList();
    }
}
