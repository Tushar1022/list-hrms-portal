package com.hrms.reward;

import com.hrms.approval.ApprovalService;
import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class RewardService {

    private static final String DOC_TYPE = "RECOGNITION";
    private static final String APPROVE = "REWARD.APPROVE.ALL";

    private final RecognitionRepository recognitionRepository;
    private final RecognitionCategoryRepository categoryRepository;
    private final AwardNominationRepository nominationRepository;
    private final RewardRecordRepository rewardRecordRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalService approvalService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public RewardService(RecognitionRepository recognitionRepository,
                         RecognitionCategoryRepository categoryRepository,
                         AwardNominationRepository nominationRepository,
                         RewardRecordRepository rewardRecordRepository,
                         EmployeeRepository employeeRepository,
                         UserAccountRepository userAccountRepository,
                         ApprovalService approvalService,
                         NotificationService notificationService,
                         AuditService auditService,
                         DataScopeHelper dataScopeHelper) {
        this.recognitionRepository = recognitionRepository;
        this.categoryRepository = categoryRepository;
        this.nominationRepository = nominationRepository;
        this.rewardRecordRepository = rewardRecordRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalService = approvalService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> feed(String visibility, String status) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("REWARD.VIEW");
        List<Recognition> list = status != null && !status.isBlank()
                ? recognitionRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(Locale.ROOT))
                : recognitionRepository.findAll();
        return list.stream()
                .filter(r -> status == null || status.isBlank() || status.equalsIgnoreCase(r.getStatus()))
                .filter(r -> visibility == null || visibility.isBlank() || visibility.equalsIgnoreCase(r.getVisibility()))
                .filter(r -> "PUBLIC".equalsIgnoreCase(r.getVisibility()) || allowed == null || allowed.contains(r.getNomineeEmployeeId())
                        || (UserDetailsServiceImpl.current().getEmployeeId() != null
                            && UserDetailsServiceImpl.current().getEmployeeId().equals(r.getNomineeEmployeeId())))
                .sorted(Comparator.comparing(Recognition::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::enrich).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> mine() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.getEmployeeId() == null) return List.of();
        return recognitionRepository.findByNomineeEmployeeIdOrderByCreatedAtDesc(principal.getEmployeeId()).stream().map(this::enrich).toList();
    }

    @Transactional
    public Recognition submit(Recognition request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (request.getNomineeEmployeeId() == null) throw new BusinessException("nomineeEmployeeId is required");
        employeeRepository.findById(request.getNomineeEmployeeId()).orElseThrow(() -> new ResourceNotFoundException("Employee", request.getNomineeEmployeeId()));
        if (request.getCategoryId() != null) categoryRepository.findById(request.getCategoryId()).orElseThrow(() -> new ResourceNotFoundException("RecognitionCategory", request.getCategoryId()));
        if (request.getMessage() == null || request.getMessage().isBlank()) throw new BusinessException("message is required");
        Recognition entity = new Recognition();
        entity.setNominatorId(principal.getId());
        entity.setNomineeEmployeeId(request.getNomineeEmployeeId());
        entity.setCategoryId(request.getCategoryId());
        entity.setMessage(request.getMessage().trim());
        entity.setVisibility(request.getVisibility() == null ? "PUBLIC" : request.getVisibility().toUpperCase(Locale.ROOT));
        entity.setStatus("PENDING");
        Recognition saved = recognitionRepository.save(entity);
        auditService.logCurrent("CREATE", "RECOGNITION", saved.getId(), "Recognition submitted");
        approvalService.initiate(DOC_TYPE, saved.getId(), principal.getId(), "Recognition for employee #" + saved.getNomineeEmployeeId());
        userAccountRepository.findByEmployeeId(saved.getNomineeEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "REWARD", "Recognition submitted",
                        "You have been nominated for recognition #" + saved.getId(), "/rewards"));
        return saved;
    }

    @Transactional
    public Recognition decide(Long id, String decision, String comments) {
        Recognition recognition = recognitionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Recognition", id));
        if (!"PENDING".equalsIgnoreCase(recognition.getStatus())) throw new BusinessException("Only pending recognitions can be decided");
        String result = approvalService.decide(DOC_TYPE, id, decision, comments, APPROVE);
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        if (Set.of("APPROVED", "REJECTED", "RETURNED").contains(normalized)) {
            recognition.setStatus(normalized);
            if ("APPROVED".equals(normalized)) {
                recognition.setAwardedAt(LocalDateTime.now());
                RecognitionCategory category = recognition.getCategoryId() == null ? null : categoryRepository.findById(recognition.getCategoryId()).orElse(null);
                RewardRecord record = new RewardRecord();
                record.setEmployeeId(recognition.getNomineeEmployeeId());
                record.setRecognitionId(id);
                record.setAwardType(category == null ? "RECOGNITION" : category.getName());
                record.setPoints(category == null ? 0 : category.getPoints());
                record.setAwardedAt(LocalDateTime.now());
                record.setRemarks(comments);
                rewardRecordRepository.save(record);
                recognition.setStatus("PUBLISHED");
            }
        }
        Recognition saved = recognitionRepository.save(recognition);
        userAccountRepository.findByEmployeeId(recognition.getNomineeEmployeeId()).ifPresent(u ->
                notificationService.notify(u.getId(), "REWARD", "Recognition " + saved.getStatus().toLowerCase(),
                        "Recognition #" + id + " was " + saved.getStatus().toLowerCase(), "/rewards"));
        return saved;
    }

    @Transactional
    public AwardNomination nominate(NominateRequest request) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getNomineeEmployeeId() != null ? request.getNomineeEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("nomineeEmployeeId is required");
        employeeRepository.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        AwardNomination nomination = new AwardNomination();
        nomination.setRecognitionId(request.getRecognitionId());
        nomination.setNomineeEmployeeId(employeeId);
        nomination.setNominationMonth(request.getNominationMonth() > 0 ? request.getNominationMonth() : LocalDate.now().getMonthValue());
        nomination.setNominationYear(request.getNominationYear() > 0 ? request.getNominationYear() : LocalDate.now().getYear());
        nomination.setReason(request.getReason());
        nomination.setStatus("NOMINATED");
        AwardNomination saved = nominationRepository.save(nomination);
        auditService.logCurrent("CREATE", "AWARD_NOMINATION", saved.getId(), "Award nomination submitted");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<AwardNomination> nominations(Long employeeId) {
        if (employeeId != null) {
            dataScopeHelper.verifyEmployeeAccess("REWARD.VIEW", employeeId);
            return nominationRepository.findByNomineeEmployeeIdOrderByCreatedAtDesc(employeeId);
        }
        return nominationRepository.findAll();
    }

    @Transactional
    public AwardNomination decideNomination(Long id, String decision, String comments) {
        AwardNomination nomination = nominationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("AwardNomination", id));
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!principal.hasPermission(APPROVE)) throw new org.springframework.security.access.AccessDeniedException("Missing " + APPROVE);
        String normalized = decision == null ? "" : decision.toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "AWARDED").contains(normalized)) throw new BusinessException("Invalid decision");
        nomination.setStatus(normalized);
        nomination.setApproverId(principal.getId());
        nomination.setDecisionComments(comments);
        if ("AWARDED".equals(normalized)) {
            RewardRecord record = new RewardRecord();
            record.setEmployeeId(nomination.getNomineeEmployeeId());
            record.setRecognitionId(nomination.getRecognitionId());
            record.setAwardType("AWARD_NOMINATION");
            record.setAwardedAt(LocalDateTime.now());
            record.setRemarks(comments);
            rewardRecordRepository.save(record);
        }
        AwardNomination saved = nominationRepository.save(nomination);
        auditService.logStatus("DECIDE_" + normalized, "AWARD_NOMINATION", id, "Nomination decision: " + normalized);
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRecognitions", recognitionRepository.count());
        out.put("publishedRecognitions", recognitionRepository.findAll().stream().filter(r -> "PUBLISHED".equalsIgnoreCase(r.getStatus()) || "APPROVED".equalsIgnoreCase(r.getStatus())).count());
        out.put("pendingApprovals", recognitionRepository.findAll().stream().filter(r -> "PENDING".equalsIgnoreCase(r.getStatus())).count());
        out.put("totalNominations", nominationRepository.count());
        out.put("totalRewardRecords", rewardRecordRepository.count());
        out.put("totalPoints", rewardRecordRepository.findAll().stream().mapToInt(RewardRecord::getPoints).sum());
        Map<Long, Map<String, Object>> byEmployee = new LinkedHashMap<>();
        for (RewardRecord r : rewardRecordRepository.findAll()) {
            Map<String, Object> row = byEmployee.computeIfAbsent(r.getEmployeeId(), id -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("employeeId", id);
                employeeRepository.findById(id).ifPresent(e -> {
                    m.put("employeeName", e.getFullName());
                    m.put("employeeCode", e.getEmployeeCode());
                });
                m.put("points", 0);
                m.put("awards", 0);
                return m;
            });
            row.put("points", (Integer) row.get("points") + r.getPoints());
            row.put("awards", (Integer) row.get("awards") + 1);
        }
        out.put("byEmployee", new ArrayList<>(byEmployee.values()));
        return out;
    }

    private Map<String, Object> enrich(Recognition r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("nominatorId", r.getNominatorId());
        userAccountRepository.findById(r.getNominatorId()).ifPresent(u -> map.put("nominatorName", u.getFullName() != null ? u.getFullName() : u.getUsername()));
        map.put("nomineeEmployeeId", r.getNomineeEmployeeId());
        employeeRepository.findById(r.getNomineeEmployeeId()).ifPresent(e -> {
            map.put("nomineeName", e.getFullName());
            map.put("nomineeCode", e.getEmployeeCode());
        });
        map.put("categoryId", r.getCategoryId());
        categoryRepository.findById(r.getCategoryId()).ifPresent(c -> {
            map.put("categoryName", c.getName());
            map.put("points", c.getPoints());
        });
        map.put("message", r.getMessage());
        map.put("visibility", r.getVisibility());
        map.put("status", r.getStatus());
        map.put("awardedAt", r.getAwardedAt());
        map.put("createdAt", r.getCreatedAt());
        return map;
    }

    @Getter
    @Setter
    public static class NominateRequest {
        private Long recognitionId;
        private Long nomineeEmployeeId;
        private int nominationMonth;
        private int nominationYear;
        private String reason;
    }
}
