package com.hrms.training;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.CsvExporter;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.notification.NotificationService;
import com.hrms.rbac.Role;
import com.hrms.rbac.RoleRepository;
import com.hrms.rbac.UserAccount;
import com.hrms.rbac.UserAccountRepository;
import com.hrms.rbac.UserRoleRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class TrainingService {

    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseAssignmentRepository assignmentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final CompletionRecordRepository completionRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DataScopeHelper dataScopeHelper;

    public TrainingService(CourseRepository courseRepository,
                           CourseModuleRepository moduleRepository,
                           CourseAssignmentRepository assignmentRepository,
                           EnrollmentRepository enrollmentRepository,
                           AssessmentRepository assessmentRepository,
                           AssessmentAttemptRepository attemptRepository,
                           CompletionRecordRepository completionRepository,
                           EmployeeRepository employeeRepository,
                           UserAccountRepository userAccountRepository,
                           UserRoleRepository userRoleRepository,
                           RoleRepository roleRepository,
                           NotificationService notificationService,
                           AuditService auditService,
                           DataScopeHelper dataScopeHelper) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.assignmentRepository = assignmentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.attemptRepository = attemptRepository;
        this.completionRepository = completionRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional
    public Course publish(Long courseId) {
        Course course = courseRepository.findById(courseId).orElseThrow(() -> new ResourceNotFoundException("Course", courseId));
        course.setStatus("PUBLISHED");
        auditService.logStatus("PUBLISH", "COURSE", courseId, "Course published");
        return courseRepository.save(course);
    }

    @Transactional(readOnly = true)
    public List<CourseModule> modules(Long courseId) {
        courseRepository.findById(courseId).orElseThrow(() -> new ResourceNotFoundException("Course", courseId));
        return moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
    }

    @Transactional
    public List<CourseAssignment> assign(AssignRequest request) {
        if (request == null || request.getCourseId() == null) throw new BusinessException("courseId is required");
        Course course = courseRepository.findById(request.getCourseId()).orElseThrow(() -> new ResourceNotFoundException("Course", request.getCourseId()));
        Set<Long> employeeIds = new LinkedHashSet<>();
        if (request.getEmployeeIds() != null) employeeIds.addAll(request.getEmployeeIds());
        if (request.getDepartmentId() != null) {
            employeeRepository.findByDepartmentId(request.getDepartmentId()).forEach(e -> employeeIds.add(e.getId()));
        }
        if (request.getRoleCode() != null && !request.getRoleCode().isBlank()) {
            String roleCode = request.getRoleCode().trim().toUpperCase(Locale.ROOT);
            Role role = roleRepository.findByCode(roleCode).orElse(null);
            if (role != null) {
                for (UserAccount account : userAccountRepository.findAll()) {
                    if (account.getEmployeeId() == null) continue;
                    boolean hasRole = userRoleRepository.findByUserId(account.getId()).stream()
                            .anyMatch(ur -> ur.isActive() && role.getId().equals(ur.getRoleId()));
                    if (hasRole) employeeIds.add(account.getEmployeeId());
                }
            }
        }
        if (employeeIds.isEmpty()) throw new BusinessException("No target employees resolved");
        UserPrincipal principal = UserDetailsServiceImpl.current();
        List<CourseAssignment> created = new ArrayList<>();
        for (Long employeeId : employeeIds) {
            employeeRepository.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
            CourseAssignment assignment = assignmentRepository.findByCourseIdAndEmployeeId(course.getId(), employeeId).orElseGet(CourseAssignment::new);
            assignment.setCourseId(course.getId());
            assignment.setEmployeeId(employeeId);
            assignment.setAssignedDate(LocalDate.now());
            assignment.setDueDate(request.getDueDate());
            if (assignment.getStatus() == null || assignment.getStatus().isBlank()) assignment.setStatus("ASSIGNED");
            assignment.setAssignedBy(principal.getId());
            CourseAssignment saved = assignmentRepository.save(assignment);
            Enrollment enrollment = enrollmentRepository.findByCourseIdAndEmployeeId(course.getId(), employeeId).orElseGet(Enrollment::new);
            enrollment.setCourseId(course.getId());
            enrollment.setEmployeeId(employeeId);
            enrollment.setEnrolledAt(LocalDateTime.now());
            if (enrollment.getStatus() == null || enrollment.getStatus().isBlank()) enrollment.setStatus("ENROLLED");
            enrollmentRepository.save(enrollment);
            userAccountRepository.findByEmployeeId(employeeId).ifPresent(u ->
                    notificationService.notify(u.getId(), "TRAINING", "Course assigned",
                            "You were assigned to course '" + course.getTitle() + "'.", "/training/my-courses"));
            created.add(saved);
        }
        auditService.logCurrent("ASSIGN", "COURSE", course.getId(), "Assigned course to " + created.size() + " employees");
        return created;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> myAssignments() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.getEmployeeId() == null) return List.of();
        return assignmentRepository.findByEmployeeIdOrderByCreatedAtDesc(principal.getEmployeeId()).stream()
                .map(this::enrichAssignment).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> allAssignments(Long courseId, String status) {
        List<CourseAssignment> list = courseId != null
                ? assignmentRepository.findByCourseIdOrderByCreatedAtDesc(courseId)
                : assignmentRepository.findAll();
        return list.stream()
                .filter(a -> status == null || status.isBlank() || status.equalsIgnoreCase(a.getStatus()))
                .sorted(Comparator.comparing(CourseAssignment::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::enrichAssignment).toList();
    }

    @Transactional
    public CourseAssignment markInProgress(Long assignmentId) {
        CourseAssignment assignment = assignmentRepository.findById(assignmentId).orElseThrow(() -> new ResourceNotFoundException("CourseAssignment", assignmentId));
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean own = principal.getEmployeeId() != null && principal.getEmployeeId().equals(assignment.getEmployeeId());
        if (!own) dataScopeHelper.verifyEmployeeAccess("TRAINING.VIEW", assignment.getEmployeeId());
        assignment.setStatus("IN_PROGRESS");
        enrollmentRepository.findByCourseIdAndEmployeeId(assignment.getCourseId(), assignment.getEmployeeId()).ifPresent(e -> {
            e.setStatus("ENROLLED");
            enrollmentRepository.save(e);
        });
        return assignmentRepository.save(assignment);
    }

    @Transactional
    public AssessmentAttempt attempt(Long assessmentId, AttemptRequest request) {
        Assessment assessment = assessmentRepository.findById(assessmentId).orElseThrow(() -> new ResourceNotFoundException("Assessment", assessmentId));
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : principal.getEmployeeId();
        if (employeeId == null) throw new BusinessException("employeeId is required");
        boolean own = principal.getEmployeeId() != null && principal.getEmployeeId().equals(employeeId);
        if (!own) dataScopeHelper.verifyEmployeeAccess("TRAINING.VIEW", employeeId);
        int score = request.getScore() == null ? 0 : request.getScore();
        boolean passed = score >= assessment.getPassScore();
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setAssessmentId(assessmentId);
        attempt.setEmployeeId(employeeId);
        attempt.setScore(score);
        attempt.setPassed(passed);
        attempt.setAttemptedAt(LocalDateTime.now());
        AssessmentAttempt saved = attemptRepository.save(attempt);
        if (passed) {
            CompletionRecord completion = completionRepository.findByCourseIdAndEmployeeId(assessment.getCourseId(), employeeId).orElseGet(CompletionRecord::new);
            completion.setCourseId(assessment.getCourseId());
            completion.setEmployeeId(employeeId);
            completion.setCompletedAt(LocalDateTime.now());
            completion.setScore(score);
            if (completion.getCertificateNumber() == null || completion.getCertificateNumber().isBlank()) {
                completion.setCertificateNumber("CERT-" + LocalDate.now().getYear() + "-" + String.format("%04d", saved.getId() % 10000));
            }
            completion.setRemarks("Passed assessment " + assessment.getTitle());
            completionRepository.save(completion);
            assignmentRepository.findByCourseIdAndEmployeeId(assessment.getCourseId(), employeeId).ifPresent(a -> {
                a.setStatus("COMPLETED");
                assignmentRepository.save(a);
            });
            enrollmentRepository.findByCourseIdAndEmployeeId(assessment.getCourseId(), employeeId).ifPresent(e -> {
                e.setStatus("COMPLETED");
                enrollmentRepository.save(e);
            });
            userAccountRepository.findByEmployeeId(employeeId).ifPresent(u ->
                    notificationService.notify(u.getId(), "TRAINING", "Course completed",
                            "You completed course assessment '" + assessment.getTitle() + "'.", "/training/completions"));
        }
        auditService.logCurrent("ATTEMPT", "ASSESSMENT", assessmentId, "Assessment attempt recorded score=" + score);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> completions(Long courseId, Long employeeId) {
        List<CompletionRecord> list;
        if (courseId != null) list = completionRepository.findByCourseIdOrderByCompletedAtDesc(courseId);
        else if (employeeId != null) list = completionRepository.findByEmployeeIdOrderByCompletedAtDesc(employeeId);
        else list = completionRepository.findAll().stream().sorted(Comparator.comparing(CompletionRecord::getCompletedAt, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds("TRAINING.REPORT.VIEW");
        return list.stream()
                .filter(c -> employeeId != null || allowed == null || allowed.contains(c.getEmployeeId()))
                .filter(c -> employeeId == null || c.getEmployeeId().equals(employeeId))
                .map(this::enrichCompletion).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> myCompletions() {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.getEmployeeId() == null) return List.of();
        return completionRepository.findByEmployeeIdOrderByCompletedAtDesc(principal.getEmployeeId()).stream().map(this::enrichCompletion).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCourses", courseRepository.count());
        out.put("publishedCourses", courseRepository.findAll().stream().filter(c -> "PUBLISHED".equalsIgnoreCase(c.getStatus())).count());
        out.put("assignments", assignmentRepository.count());
        out.put("completedAssignments", assignmentRepository.findAll().stream().filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus())).count());
        out.put("overdueAssignments", assignmentRepository.findAll().stream().filter(a -> "OVERDUE".equalsIgnoreCase(a.getStatus()) || (a.getDueDate() != null && a.getDueDate().isBefore(LocalDate.now()) && !"COMPLETED".equalsIgnoreCase(a.getStatus()))).count());
        out.put("completions", completionRepository.count());
        List<Map<String, Object>> byCourse = new ArrayList<>();
        for (Course c : courseRepository.findAll()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("courseId", c.getId());
            row.put("code", c.getCode());
            row.put("title", c.getTitle());
            row.put("mandatory", c.isMandatory());
            row.put("assignments", assignmentRepository.findByCourseIdOrderByCreatedAtDesc(c.getId()).size());
            row.put("completions", completionRepository.countByCourseId(c.getId()));
            byCourse.add(row);
        }
        out.put("courses", byCourse);
        return out;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportAssignments() {
        List<Map<String, Object>> rows = allAssignments(null, null);
        return CsvExporter.csv("training-assignments.csv", rows,
                Map.entry("Assignment ID", r -> ((Map<?, ?>) r).get("id")),
                Map.entry("Course", r -> ((Map<?, ?>) r).get("courseTitle")),
                Map.entry("Employee", r -> ((Map<?, ?>) r).get("employeeName")),
                Map.entry("Status", r -> ((Map<?, ?>) r).get("status")),
                Map.entry("Due Date", r -> ((Map<?, ?>) r).get("dueDate")));
    }

    private Map<String, Object> enrichAssignment(CourseAssignment a) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", a.getId());
        map.put("courseId", a.getCourseId());
        courseRepository.findById(a.getCourseId()).ifPresent(c -> {
            map.put("courseCode", c.getCode());
            map.put("courseTitle", c.getTitle());
        });
        map.put("employeeId", a.getEmployeeId());
        employeeRepository.findById(a.getEmployeeId()).ifPresent(e -> {
            map.put("employeeName", e.getFullName());
            map.put("employeeCode", e.getEmployeeCode());
        });
        map.put("assignedDate", a.getAssignedDate());
        map.put("dueDate", a.getDueDate());
        map.put("status", a.getStatus());
        map.put("assignedBy", a.getAssignedBy());
        map.put("createdAt", a.getCreatedAt());
        return map;
    }

    private Map<String, Object> enrichCompletion(CompletionRecord c) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", c.getId());
        map.put("courseId", c.getCourseId());
        courseRepository.findById(c.getCourseId()).ifPresent(course -> map.put("courseTitle", course.getTitle()));
        map.put("employeeId", c.getEmployeeId());
        employeeRepository.findById(c.getEmployeeId()).ifPresent(e -> map.put("employeeName", e.getFullName()));
        map.put("completedAt", c.getCompletedAt());
        map.put("score", c.getScore());
        map.put("certificateNumber", c.getCertificateNumber());
        map.put("remarks", c.getRemarks());
        return map;
    }

    @Getter
    @Setter
    public static class AssignRequest {
        private Long courseId;
        private List<Long> employeeIds;
        private Long departmentId;
        private String roleCode;
        private LocalDate dueDate;
    }

    @Getter
    @Setter
    public static class AttemptRequest {
        private Long employeeId;
        private Integer score;
    }
}
