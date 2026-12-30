package com.hrms.announcement;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.*;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AnnouncementService {

    private static final Logger log = LoggerFactory.getLogger(AnnouncementService.class);

    private final AnnouncementRepository repository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public AnnouncementService(AnnouncementRepository repository,
                               EmployeeRepository employeeRepository,
                               UserAccountRepository userAccountRepository,
                               UserRoleRepository userRoleRepository,
                               RoleRepository roleRepository,
                               NotificationService notificationService,
                               AuditService auditService) {
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Announcement> visible() {
        LocalDateTime now = LocalDateTime.now();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Employee self = principal.getEmployeeId() == null ? null : employeeRepository.findById(principal.getEmployeeId()).orElse(null);
        return repository.findByActiveTrueAndPublishedTrueOrderByPinnedDescPublishAtDesc().stream()
                .filter(a -> a.getPublishAt() == null || !a.getPublishAt().isAfter(now))
                .filter(a -> a.getExpiresAt() == null || a.getExpiresAt().isAfter(now))
                .filter(a -> matchesAudience(a, principal, self))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Announcement> all() {
        return repository.findAll();
    }

    @Transactional
    public Announcement save(Announcement request, Long id) {
        Announcement entity = id == null ? new Announcement()
                : repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Announcement", id));
        if (request.getTitle() != null && !request.getTitle().isBlank()) entity.setTitle(request.getTitle().trim());
        else if (id == null) throw new BusinessException("title is required");
        if (request.getContent() != null && !request.getContent().isBlank()) entity.setContent(request.getContent());
        else if (id == null) throw new BusinessException("content is required");
        if (request.getCategory() != null && !request.getCategory().isBlank()) entity.setCategory(request.getCategory().toUpperCase(Locale.ROOT));
        if (request.getTargetAudience() != null && !request.getTargetAudience().isBlank()) entity.setTargetAudience(request.getTargetAudience().toUpperCase(Locale.ROOT));
        if (request.getTargetValue() != null) entity.setTargetValue(request.getTargetValue());
        if (request.getPublishAt() != null) entity.setPublishAt(request.getPublishAt());
        if (request.getExpiresAt() != null) entity.setExpiresAt(request.getExpiresAt());
        entity.setPinned(request.isPinned());
        boolean wasPublished = entity.isPublished();
        entity.setPublished(request.isPublished());
        Announcement saved = repository.save(entity);
        if (id == null) auditService.logCurrent("CREATE", "ANNOUNCEMENT", saved.getId(), "Created announcement: " + saved.getTitle());
        else auditService.logUpdate(saved, "ANNOUNCEMENT");
        if (saved.isPublished() && !wasPublished) {
            notifyTargetedUsers(saved);
        }
        return saved;
    }

    @Transactional
    public Announcement publish(Long id) {
        Announcement announcement = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Announcement", id));
        announcement.setPublished(true);
        if (announcement.getPublishAt() == null) announcement.setPublishAt(LocalDateTime.now());
        Announcement saved = repository.save(announcement);
        auditService.logStatus("PUBLISH", "ANNOUNCEMENT", id, "Published announcement: " + saved.getTitle());
        notifyTargetedUsers(saved);
        return saved;
    }

    @Transactional
    public Announcement deactivate(Long id) {
        Announcement announcement = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Announcement", id));
        announcement.setActive(false);
        announcement.setPublished(false);
        auditService.logStatus("DEACTIVATE", "ANNOUNCEMENT", id, "Deactivated announcement");
        return repository.save(announcement);
    }

    private boolean matchesAudience(Announcement a, UserPrincipal principal, Employee self) {
        String audience = a.getTargetAudience() == null ? "ALL" : a.getTargetAudience().toUpperCase(Locale.ROOT);
        String value = a.getTargetValue();
        return switch (audience) {
            case "ALL", "" -> true;
            case "DEPARTMENT" -> value == null || (self != null && self.getDepartmentId() != null
                    && self.getDepartmentId().toString().equals(value));
            case "LOCATION" -> value == null || (self != null && self.getLocationId() != null
                    && self.getLocationId().toString().equals(value));
            case "ROLE" -> value == null || principal.getRoles().stream().anyMatch(r -> r.equalsIgnoreCase(value));
            default -> true;
        };
    }

    private void notifyTargetedUsers(Announcement a) {
        try {
            String audience = a.getTargetAudience() == null ? "ALL" : a.getTargetAudience().toUpperCase(Locale.ROOT);
            String value = a.getTargetValue();
            for (UserAccount account : userAccountRepository.findAll()) {
                if (!account.isActive()) continue;
                if ("ALL".equals(audience) || audience.isBlank()) {
                    send(a, account);
                    continue;
                }
                if ("ROLE".equals(audience)) {
                    if (value != null && userRoleRepository.findByUserId(account.getId()).stream().anyMatch(ur ->
                            ur.isActive() && roleMatches(ur.getRoleId(), value))) send(a, account);
                    continue;
                }
                if (account.getEmployeeId() == null) continue;
                Employee employee = employeeRepository.findById(account.getEmployeeId()).orElse(null);
                if (employee == null) continue;
                if ("DEPARTMENT".equals(audience) && employee.getDepartmentId() != null
                        && employee.getDepartmentId().toString().equals(value)) send(a, account);
                if ("LOCATION".equals(audience) && employee.getLocationId() != null
                        && employee.getLocationId().toString().equals(value)) send(a, account);
            }
        } catch (Exception ex) {
            log.warn("Announcement notification best-effort failed: {}", ex.getMessage());
        }
    }

    private boolean roleMatches(Long roleId, String value) {
        Role role = roleRepository.findById(roleId).orElse(null);
        return role != null && role.isActive() && value.equalsIgnoreCase(role.getCode());
    }

    private void send(Announcement a, UserAccount account) {
        notificationService.notify(account.getId(), "ANNOUNCEMENT", a.getTitle(),
                a.getContent() != null && a.getContent().length() > 300 ? a.getContent().substring(0, 300) : a.getContent(),
                "/announcements/" + a.getId());
    }
}
