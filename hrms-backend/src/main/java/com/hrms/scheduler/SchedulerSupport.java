package com.hrms.scheduler;

import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.Role;
import com.hrms.rbac.RoleRepository;
import com.hrms.rbac.UserAccount;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.rbac.UserRole;
import com.hrms.rbac.UserRoleRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class SchedulerSupport {

    private final EmployeeRepository employeeRepo;
    private final UserAccountRepository userRepo;
    private final UserRoleRepository userRoleRepo;
    private final RoleRepository roleRepo;
    private final NotificationService notificationService;

    public SchedulerSupport(EmployeeRepository employeeRepo,
                            UserAccountRepository userRepo,
                            UserRoleRepository userRoleRepo,
                            RoleRepository roleRepo,
                            NotificationService notificationService) {
        this.employeeRepo = employeeRepo;
        this.userRepo = userRepo;
        this.userRoleRepo = userRoleRepo;
        this.roleRepo = roleRepo;
        this.notificationService = notificationService;
    }

    public List<Employee> activeEmployees() {
        return employeeRepo.findAll().stream()
                .filter(Employee::isActive)
                .filter(e -> e.getEmploymentStatus() == null || e.getEmploymentStatus().isBlank()
                        || "ACTIVE".equalsIgnoreCase(e.getEmploymentStatus()))
                .toList();
    }

    public Map<Long, Employee> employeeMap() {
        return employeeRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity(), (a, b) -> a));
    }

    public void notifyEmployee(Long employeeId, String category, String title, String message, String link) {
        if (employeeId == null) return;
        userRepo.findByEmployeeId(employeeId)
                .ifPresent(account -> notifyUser(account.getId(), category, title, message, link));
    }

    public void notifyUser(Long userId, String category, String title, String message, String link) {
        if (userId == null) return;
        try {
            notificationService.notify(userId, category, title, message, link);
        } catch (Exception ex) {
            org.slf4j.LoggerFactory.getLogger("com.hrms.SCHEDULER")
                    .warn("Notification failed for userId={}: {}", userId, ex.getMessage());
        }
    }

    public Set<Long> roleUserIds(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) return Set.of();
        Set<String> normalized = roleCodes.stream()
                .filter(code -> code != null && !code.isBlank())
                .map(code -> code.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Map<Long, Role> roleMap = roleRepo.findAll().stream()
                .filter(Role::isActive)
                .filter(r -> r.getCode() != null && normalized.contains(r.getCode().toUpperCase(Locale.ROOT)))
                .collect(Collectors.toMap(Role::getId, Function.identity(), (a, b) -> a));
        if (roleMap.isEmpty()) return Set.of();
        Set<Long> userIds = new LinkedHashSet<>();
        for (UserRole ur : userRoleRepo.findAll()) {
            if (!ur.isActive()) continue;
            if (!roleMap.containsKey(ur.getRoleId())) continue;
            userRepo.findById(ur.getUserId())
                    .filter(UserAccount::isActive)
                    .ifPresent(account -> userIds.add(account.getId()));
        }
        return userIds;
    }

    public void notifyRoles(Collection<String> roleCodes, String category, String title, String message, String link) {
        for (Long userId : roleUserIds(roleCodes)) {
            notifyUser(userId, category, title, message, link);
        }
    }

    public static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal normalize(BigDecimal value) {
        return nvl(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static String statusOf(String status) {
        return status == null ? "" : status.toUpperCase(Locale.ROOT);
    }

    public static String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
