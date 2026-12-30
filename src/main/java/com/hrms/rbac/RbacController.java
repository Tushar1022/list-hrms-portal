package com.hrms.rbac;

import com.hrms.audit.AuditLog;
import com.hrms.audit.AuditLogRepository;
import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.data.domain.*;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/rbac")
@RequirePermission("SECURITY.ACCESS.MANAGE")
public class RbacController {

    private final RbacService rbacService;
    private final UserAccountRepository userAccountRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuditLogRepository auditLogRepository;
    private final com.hrms.audit.AuditService auditService;

    public RbacController(RbacService rbacService,
                          UserAccountRepository userAccountRepository,
                          RoleRepository roleRepository,
                          PermissionRepository permissionRepository,
                          UserRoleRepository userRoleRepository,
                          AuditLogRepository auditLogRepository,
                          com.hrms.audit.AuditService auditService) {
        this.rbacService = rbacService;
        this.userAccountRepository = userAccountRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditService = auditService;
    }

    @GetMapping("/users")
    public ApiResponse<PageResponse<UserAccount>> users(@RequestParam MultiValueMap<String, String> params) {
        int page = parseInt(params.getFirst("page"), 0);
        int size = parseInt(params.getFirst("size"), 25);
        String search = params.getFirst("search");
        Pageable pageable = PageRequest.of(page, Math.min(200, size), Sort.by(Sort.Direction.DESC, "id"));
        Page<UserAccount> result;
        if (search != null && !search.isBlank()) {
            String q = search.toLowerCase();
            result = userAccountRepository.findAll((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("username")), "%" + q + "%"),
                    cb.like(cb.lower(root.get("email")), "%" + q + "%"),
                    cb.like(cb.lower(root.get("fullName")), "%" + q + "%")
            ), pageable);
        } else {
            result = userAccountRepository.findAll(pageable);
        }
        return ApiResponse.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast()));
    }

    @GetMapping("/users/{id}/roles")
    public ApiResponse<Map<String, Object>> userRoles(@PathVariable Long id) {
        return ApiResponse.ok(rbacService.userRoles(id));
    }

    @PostMapping("/users")
    public ApiResponse<UserAccount> createUser(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok("User created", rbacService.createUser(body));
    }

    @PutMapping("/users/{id}")
    public ApiResponse<UserAccount> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok("User updated", rbacService.updateUser(id, body));
    }

    @PostMapping("/users/{id}/reset-access")
    @RequirePermission("SECURITY.ACCESS.MANAGE")
    public ApiResponse<UserAccount> resetAccess(@PathVariable Long id) {
        return ApiResponse.ok("Access reset", rbacService.resetAccess(id));
    }

    @PostMapping("/users/{id}/roles")
    public ApiResponse<Void> assignUserRoles(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        rbacService.assignUserRoles(id, toLongList(body.get("roleIds")));
        return ApiResponse.ok("Roles assigned", null);
    }

    @PostMapping("/user-roles")
    public ApiResponse<UserRole> addUserRole(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long roleId = Long.valueOf(body.get("roleId").toString());
        LocalDate from = body.get("effectiveFrom") == null ? null : LocalDate.parse(body.get("effectiveFrom").toString());
        LocalDate to = body.get("effectiveTo") == null ? null : LocalDate.parse(body.get("effectiveTo").toString());
        return ApiResponse.ok("Role assigned", rbacService.addUserRole(userId, roleId, from, to));
    }

    @GetMapping("/roles")
    public ApiResponse<List<Role>> roles() {
        return ApiResponse.ok(roleRepository.findAllByOrderByNameAsc());
    }

    @PostMapping("/roles")
    public ApiResponse<Role> createRole(@RequestBody Role role) {
        if (roleRepository.findByCode(role.getCode()).isPresent()) {
            throw new com.hrms.common.BusinessException("Role code already exists");
        }
        role.setId(null);
        role.setSystemRole(false);
        Role saved = roleRepository.save(role);
        auditService.logCurrent("ACCESS.ROLE_CREATED", "Role", saved.getId(), "Created role " + saved.getCode());
        return ApiResponse.ok("Role created", saved);
    }

    @PutMapping("/roles/{id}")
    public ApiResponse<Role> updateRole(@PathVariable Long id, @RequestBody Role patch) {
        Role role = roleRepository.findById(id).orElseThrow(() -> new com.hrms.common.ResourceNotFoundException("Role", id));
        if (patch.getName() != null) role.setName(patch.getName());
        if (patch.getDescription() != null) role.setDescription(patch.getDescription());
        role.setActive(patch.isActive());
        Role saved = roleRepository.save(role);
        return ApiResponse.ok("Role updated", saved);
    }

    @PostMapping("/roles/{id}/clone")
    public ApiResponse<Role> cloneRole(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ApiResponse.ok("Role cloned", rbacService.cloneRole(id, body.get("code"), body.get("name")));
    }

    @GetMapping("/roles/{id}/permissions")
    public ApiResponse<Map<String, Object>> rolePermissions(@PathVariable Long id) {
        return ApiResponse.ok(rbacService.rolePermissions(id));
    }

    @PutMapping("/roles/{id}/permissions")
    public ApiResponse<Void> assignRolePermissions(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        rbacService.assignRolePermissions(id, toLongList(body.get("permissionIds")));
        return ApiResponse.ok("Permissions assigned", null);
    }

    @GetMapping("/permissions")
    @RequirePermission({"SECURITY.ACCESS.MANAGE", "AUDIT.VIEW.ALL"})
    public ApiResponse<List<Permission>> permissions() {
        return ApiResponse.ok(rbacService.permissionCatalog());
    }

    @GetMapping("/access-review")
    public ApiResponse<List<Map<String, Object>>> accessReview() {
        return ApiResponse.ok(rbacService.accessReview());
    }

    @GetMapping("/access-audit")
    public ApiResponse<PageResponse<AuditLog>> accessAudit(@RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "25") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(200, size), Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditLog> result = auditLogRepository.findAll((root, query, cb) ->
                cb.like(root.get("action"), "ACCESS.%"), pageable);
        return ApiResponse.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast()));
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static List<Long> toLongList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        return list.stream().filter(Objects::nonNull).map(v -> Long.valueOf(v.toString())).toList();
    }
}
