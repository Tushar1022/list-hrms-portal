package com.hrms.notification;

import com.hrms.common.BusinessException;
import com.hrms.rbac.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserAccountRepository userAccountRepository;
    private final JavaMailSender mailSender;
    private final boolean mailEnabled;

    public NotificationService(NotificationRepository notificationRepository,
                               UserAccountRepository userAccountRepository,
                               @Value("${app.mail.enabled:false}") boolean mailEnabled,
                               org.springframework.beans.factory.ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.notificationRepository = notificationRepository;
        this.userAccountRepository = userAccountRepository;
        this.mailEnabled = mailEnabled;
        this.mailSender = mailSenderProvider.getIfAvailable();
    }

    @Transactional
    public void notify(Long userId, String category, String title, String message, String link) {
        if (userId == null) return;
        Notification n = new Notification();
        n.setUserId(userId);
        n.setCategory(category);
        n.setTitle(title);
        n.setMessage(message);
        n.setLink(link);
        notificationRepository.save(n);
        if (mailEnabled) {
            userAccountRepository.findById(userId).ifPresent(account -> sendEmail(account.getEmail(), title, message));
        }
    }

    private void sendEmail(String to, String subject, String body) {
        try {
            if (mailSender == null || to == null || to.isBlank()) return;
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(to);
            msg.setSubject("HRMS Portal: " + subject);
            msg.setText(body == null ? "" : body);
            mailSender.send(msg);
        } catch (Exception ex) {
            log.warn("Email notification failed: {}", ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> inbox(Long userId) {
        return notificationRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalseAndActiveTrue(userId);
    }

    @Transactional
    public Notification markRead(Long id, Long userId) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Notification not found"));
        if (!n.getUserId().equals(userId)) throw new BusinessException("Not your notification");
        n.setRead(true);
        return notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(userId).forEach(n -> {
            if (!n.isRead()) {
                n.setRead(true);
                notificationRepository.save(n);
            }
        });
    }
}
