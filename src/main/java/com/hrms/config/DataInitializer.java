package com.hrms.config;

import com.hrms.announcement.Announcement;
import com.hrms.announcement.AnnouncementRepository;
import com.hrms.approval.ApprovalStep;
import com.hrms.approval.ApprovalStepRepository;
import com.hrms.attendance.AttendancePolicy;
import com.hrms.attendance.AttendancePolicyRepository;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveBalanceRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.organization.*;
import com.hrms.rbac.*;
import com.hrms.reward.RecognitionCategory;
import com.hrms.reward.RecognitionCategoryRepository;
import com.hrms.schedule.Shift;
import com.hrms.schedule.ShiftRepository;
import com.hrms.training.Course;
import com.hrms.training.CourseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganizationProfileRepository organizationProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final LocationRepository locationRepository;
    private final TeamRepository teamRepository;
    private final HolidayRepository holidayRepository;
    private final EmploymentTypeRepository employmentTypeRepository;
    private final EmploymentStatusRepository employmentStatusRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final ShiftRepository shiftRepository;
    private final AttendancePolicyRepository attendancePolicyRepository;
    private final ApprovalStepRepository approvalStepRepository;
    private final RecognitionCategoryRepository recognitionCategoryRepository;
    private final AnnouncementRepository announcementRepository;
    private final CourseRepository courseRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;
    @Value("${app.seed.demo-data:true}")
    private boolean seedDemoData;
    @Value("${app.seed.default-password:ChangeMe@123}")
    private String defaultPassword;

    public DataInitializer(RoleRepository roleRepository,
                           PermissionRepository permissionRepository,
                           RolePermissionRepository rolePermissionRepository,
                           UserRoleRepository userRoleRepository,
                           UserAccountRepository userAccountRepository,
                           OrganizationProfileRepository organizationProfileRepository,
                           DepartmentRepository departmentRepository,
                           DesignationRepository designationRepository,
                           LocationRepository locationRepository,
                           TeamRepository teamRepository,
                           HolidayRepository holidayRepository,
                           EmploymentTypeRepository employmentTypeRepository,
                           EmploymentStatusRepository employmentStatusRepository,
                           EmployeeRepository employeeRepository,
                           LeaveTypeRepository leaveTypeRepository,
                           LeaveBalanceRepository leaveBalanceRepository,
                           ShiftRepository shiftRepository,
                           AttendancePolicyRepository attendancePolicyRepository,
                           ApprovalStepRepository approvalStepRepository,
                           RecognitionCategoryRepository recognitionCategoryRepository,
                           AnnouncementRepository announcementRepository,
                           CourseRepository courseRepository,
                           PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.userAccountRepository = userAccountRepository;
        this.organizationProfileRepository = organizationProfileRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.locationRepository = locationRepository;
        this.teamRepository = teamRepository;
        this.holidayRepository = holidayRepository;
        this.employmentTypeRepository = employmentTypeRepository;
        this.employmentStatusRepository = employmentStatusRepository;
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.shiftRepository = shiftRepository;
        this.attendancePolicyRepository = attendancePolicyRepository;
        this.approvalStepRepository = approvalStepRepository;
        this.recognitionCategoryRepository = recognitionCategoryRepository;
        this.announcementRepository = announcementRepository;
        this.courseRepository = courseRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) return;
        Map<String, Permission> perms = seedPermissions();
        Map<String, Role> roles = seedRoles(perms);
        seedOrganization();
        if (seedDemoData) {
            seedDemoData(roles);
        }
        log.info("HRMS seed completed");
    }

    private Map<String, Permission> seedPermissions() {
        List<String[]> defs = new ArrayList<>();
        add(defs, "DASHBOARD", "VIEW", new String[]{"OWN","REPORTING_LINE","DEPARTMENT","LOCATION","ALL","HR","MANAGER","FINANCE","TRAINING"}, false, "View dashboard");
        add(defs, "ORG", "PROFILE", new String[]{"VIEW","MANAGE"}, false, "Organization profile");
        add(defs, "ORG", "MASTER", new String[]{"VIEW","MANAGE"}, false, "Organization masters");
        add(defs, "EMPLOYEE", "VIEW", new String[]{"OWN","REPORTING_LINE","DEPARTMENT","LOCATION","ALL","SENSITIVE"}, false, "View employees");
        add(defs, "EMPLOYEE", "CREATE", null, false, "Create employees");
        add(defs, "EMPLOYEE", "UPDATE", null, false, "Update employees");
        add(defs, "EMPLOYEE", "DEACTIVATE", null, false, "Deactivate employees");
        add(defs, "EMPLOYEE", "VIEW_SENSITIVE", null, true, "View sensitive employee data");
        add(defs, "LIFECYCLE", "VIEW", new String[]{"DEPARTMENT","ALL"}, false, "View lifecycle records");
        add(defs, "LIFECYCLE", "MANAGE", null, false, "Manage lifecycle records");
        add(defs, "ATTENDANCE", "VIEW", new String[]{"OWN","REPORTING_LINE","DEPARTMENT","ALL"}, false, "View attendance");
        add(defs, "ATTENDANCE", "MANAGE", null, false, "Manage attendance records");
        add(defs, "ATTENDANCE", "REGULARIZE", new String[]{"OWN","REPORTING_LINE","ALL"}, false, "Regularize attendance");
        add(defs, "ATTENDANCE", "POLICY", new String[]{"VIEW","MANAGE"}, false, "Attendance policy");
        add(defs, "LEAVE", "VIEW", new String[]{"OWN","REPORTING_LINE","DEPARTMENT","ALL"}, false, "View leave");
        add(defs, "LEAVE", "APPLY", null, false, "Apply leave");
        add(defs, "LEAVE", "APPROVE", new String[]{"REPORTING_LINE","DEPARTMENT","ALL"}, false, "Approve leave");
        add(defs, "LEAVE", "POLICY", new String[]{"VIEW","MANAGE"}, false, "Leave policy");
        add(defs, "LEAVE", "REPORT", new String[]{"VIEW"}, false, "Leave reports");
        add(defs, "SCHEDULE", "VIEW", new String[]{"OWN","TEAM"}, false, "View schedules");
        add(defs, "SCHEDULE", "MANAGE", null, false, "Manage schedules");
        add(defs, "SCHEDULE", "REQUEST", new String[]{"OWN"}, false, "Request shift change");
        add(defs, "SCHEDULE", "APPROVE", new String[]{"REPORTING_LINE"}, false, "Approve shift changes");
        add(defs, "SCHEDULE", "REPORT", new String[]{"VIEW"}, false, "Schedule reports");
        add(defs, "REQUEST", "TYPE", new String[]{"VIEW","MANAGE"}, false, "Request types");
        add(defs, "REQUEST", "VIEW", new String[]{"OWN","DEPARTMENT","ALL"}, false, "View HR requests");
        add(defs, "REQUEST", "SUBMIT", null, false, "Submit HR requests");
        add(defs, "REQUEST", "APPROVE", new String[]{"DEPARTMENT","ALL"}, false, "Approve HR requests");
        add(defs, "REQUEST", "REPORT", new String[]{"VIEW"}, false, "Request reports");
        add(defs, "REIMBURSEMENT", "VIEW", new String[]{"OWN","DEPARTMENT","ALL"}, false, "View reimbursements");
        add(defs, "REIMBURSEMENT", "SUBMIT", null, false, "Submit reimbursement");
        add(defs, "REIMBURSEMENT", "APPROVE", new String[]{"REPORTING_LINE","DEPARTMENT"}, false, "Approve reimbursement");
        add(defs, "REIMBURSEMENT", "PAYMENT", new String[]{"UPDATE"}, true, "Update reimbursement payment");
        add(defs, "REIMBURSEMENT", "POLICY", new String[]{"VIEW","MANAGE"}, false, "Reimbursement policy");
        add(defs, "REIMBURSEMENT", "REPORT", new String[]{"VIEW"}, false, "Reimbursement reports");
        add(defs, "PAYROLL", "VIEW", new String[]{"OWN","ALL"}, true, "View payroll");
        add(defs, "PAYROLL", "CONFIGURE", null, true, "Configure payroll");
        add(defs, "PAYROLL", "PROCESS", null, true, "Process payroll");
        add(defs, "PAYROLL", "APPROVE", null, true, "Approve payroll");
        add(defs, "DOCUMENT", "VIEW", new String[]{"OWN","DEPARTMENT","ALL"}, false, "View documents");
        add(defs, "DOCUMENT", "UPLOAD", null, false, "Upload documents");
        add(defs, "DOCUMENT", "VERIFY", null, false, "Verify documents");
        add(defs, "DOCUMENT", "TEMPLATE", new String[]{"MANAGE"}, false, "Manage letter templates");
        add(defs, "DOCUMENT", "LETTER", new String[]{"REQUEST","APPROVE"}, false, "Letter requests");
        add(defs, "TRAINING", "VIEW", null, false, "View training");
        add(defs, "TRAINING", "COURSE", new String[]{"MANAGE"}, false, "Manage courses");
        add(defs, "TRAINING", "ASSIGN", null, false, "Assign training");
        add(defs, "TRAINING", "REPORT", new String[]{"VIEW"}, false, "Training reports");
        add(defs, "REWARD", "VIEW", null, false, "View rewards");
        add(defs, "REWARD", "NOMINATE", null, false, "Nominate for rewards");
        add(defs, "REWARD", "APPROVE", new String[]{"ALL"}, false, "Approve rewards");
        add(defs, "REWARD", "CONFIGURE", null, false, "Configure rewards");
        add(defs, "REWARD", "REPORT", new String[]{"VIEW"}, false, "Reward reports");
        add(defs, "ANNOUNCEMENT", "VIEW", null, false, "View announcements");
        add(defs, "ANNOUNCEMENT", "MANAGE", null, false, "Manage announcements");
        add(defs, "EXIT", "VIEW", new String[]{"OWN","DEPARTMENT","ALL"}, false, "View exit records");
        add(defs, "EXIT", "INITIATE", null, false, "Initiate exit");
        add(defs, "EXIT", "APPROVE", new String[]{"DEPARTMENT","ALL"}, false, "Approve exit");
        add(defs, "EXIT", "MANAGE", null, false, "Manage exit");
        add(defs, "EXIT", "CLEARANCE", new String[]{"VIEW","UPDATE"}, false, "Exit clearance");
        add(defs, "AUDIT", "VIEW", new String[]{"ALL"}, true, "View audit logs");
        add(defs, "SECURITY", "ACCESS", new String[]{"MANAGE"}, true, "Manage access");
        add(defs, "SYSTEM", "SETTINGS", new String[]{"VIEW","MANAGE"}, true, "System settings");
        add(defs, "APPROVAL", "WORKFLOW", new String[]{"MANAGE"}, true, "Manage approval workflows");
        add(defs, "APPROVAL", "DECIDE", null, false, "Decide approvals");
        add(defs, "REPORT", "HEADCOUNT", new String[]{"VIEW"}, false, "Headcount report");
        add(defs, "REPORT", "ATTENDANCE", new String[]{"VIEW"}, false, "Attendance report");
        add(defs, "REPORT", "LEAVE", new String[]{"VIEW"}, false, "Leave report");
        add(defs, "REPORT", "REIMBURSEMENT", new String[]{"VIEW"}, false, "Reimbursement report");
        add(defs, "REPORT", "PAYROLL", new String[]{"VIEW"}, true, "Payroll report");
        add(defs, "REPORT", "TRAINING", new String[]{"VIEW"}, false, "Training report");
        add(defs, "REPORT", "RECOGNITION", new String[]{"VIEW"}, false, "Recognition report");
        add(defs, "DOCUMENT", "STUDIO", new String[]{"VIEW", "GENERATE", "VERIFY"}, false, "Document studio access");
        defs.add(new String[]{"DOCUMENT.STUDIO.TEMPLATE.MANAGE", "DOCUMENT", "STUDIO.TEMPLATE", "MANAGE", "0", "Manage document studio templates"});
        add(defs, "SYSTEM", "JOB", new String[]{"VIEW", "RUN"}, false, "Scheduled job administration");
        add(defs, "EMPLOYEE", "IMPORT", null, false, "Import employees via CSV");
        add(defs, "EMPLOYEE", "EXPORT", null, false, "Export employee data and templates");
        add(defs, "REPORT", "EXPORT", null, false, "Export report and analytics datasets");
        add(defs, "GLOBAL", "SEARCH", null, false, "Global search and calendar");
        add(defs, "REPORT", "ANALYTICS", new String[]{"VIEW"}, false, "View HR analytics");

        Map<String, Permission> result = new HashMap<>();
        for (String[] d : defs) {
            String code = d[0];
            Permission p = permissionRepository.findByCode(code).orElseGet(Permission::new);
            p.setCode(code);
            p.setModule(d[1]);
            p.setAction(d[2]);
            p.setDataScope(d[3].isEmpty() ? null : d[3]);
            p.setSensitive("1".equals(d[4]));
            p.setDescription(d[5]);
            p.setActive(true);
            result.put(code, permissionRepository.save(p));
        }
        return result;
    }

    private void add(List<String[]> defs, String module, String action, String[] scopes, boolean sensitive, String description) {
        if (scopes == null) {
            String code = module + "." + action;
            defs.add(new String[]{code, module, action, "", sensitive ? "1" : "0", description});
        } else {
            for (String scope : scopes) {
                String code = module + "." + action + "." + scope;
                defs.add(new String[]{code, module, action, scope, sensitive ? "1" : "0", description + " (" + scope.toLowerCase() + ")"});
            }
        }
    }

    private Map<String, Role> seedRoles(Map<String, Permission> perms) {
        Map<String, Role> roles = new HashMap<>();
        roles.put("ROLE_ADMIN", ensureRole("ROLE_ADMIN", "System Administrator", "Full system access", true));
        roles.put("ROLE_HR_ADMIN", ensureRole("ROLE_HR_ADMIN", "HR Administrator", "HR administration", true));
        roles.put("ROLE_HR_EXECUTIVE", ensureRole("ROLE_HR_EXECUTIVE", "HR Executive", "HR operations", true));
        roles.put("ROLE_MANAGER", ensureRole("ROLE_MANAGER", "Manager / Team Lead", "Team management and approvals", true));
        roles.put("ROLE_PAYROLL_ADMIN", ensureRole("ROLE_PAYROLL_ADMIN", "Payroll Administrator", "Payroll processing", true));
        roles.put("ROLE_FINANCE", ensureRole("ROLE_FINANCE", "Finance User", "Reimbursement verification and finance reports", true));
        roles.put("ROLE_TRAINING_ADMIN", ensureRole("ROLE_TRAINING_ADMIN", "Training Administrator", "Training and courses", true));
        roles.put("ROLE_EMPLOYEE", ensureRole("ROLE_EMPLOYEE", "Employee", "Employee self service", true));
        roles.put("ROLE_AUDITOR", ensureRole("ROLE_AUDITOR", "Auditor / Read-only", "Read-only access", true));

        assignRolePermissions(roles.get("ROLE_ADMIN"), perms.keySet());
        assignRolePermissions(roles.get("ROLE_HR_ADMIN"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.HR", "DASHBOARD.VIEW.ALL", "DASHBOARD.VIEW.OWN", "ORG.", "EMPLOYEE.", "LIFECYCLE.", "ATTENDANCE.", "LEAVE.", "SCHEDULE.", "REQUEST.", "REIMBURSEMENT.VIEW", "REIMBURSEMENT.REPORT", "DOCUMENT.", "TRAINING.", "REWARD.", "ANNOUNCEMENT.", "EXIT.", "REPORT.", "APPROVAL."),
                "SYSTEM.JOB.VIEW", "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_HR_EXECUTIVE"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","DASHBOARD.VIEW.DEPARTMENT","ORG.MASTER.VIEW","EMPLOYEE.VIEW.OWN","EMPLOYEE.VIEW.DEPARTMENT","EMPLOYEE.UPDATE","LIFECYCLE.VIEW.DEPARTMENT","LIFECYCLE.MANAGE","ATTENDANCE.VIEW.OWN","ATTENDANCE.VIEW.DEPARTMENT","ATTENDANCE.MANAGE","LEAVE.VIEW.OWN","LEAVE.VIEW.DEPARTMENT","LEAVE.APPLY","REQUEST.VIEW.OWN","REQUEST.VIEW.DEPARTMENT","REQUEST.SUBMIT","REQUEST.APPROVE.DEPARTMENT","DOCUMENT.VIEW.OWN","DOCUMENT.VIEW.DEPARTMENT","DOCUMENT.UPLOAD","DOCUMENT.LETTER.REQUEST","TRAINING.VIEW","ANNOUNCEMENT.VIEW","REWARD.VIEW","REWARD.NOMINATE","EXIT.VIEW.DEPARTMENT"),
                "DOCUMENT.STUDIO.VIEW", "DOCUMENT.STUDIO.GENERATE", "DOCUMENT.STUDIO.VERIFY", "EMPLOYEE.EXPORT", "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_MANAGER"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","DASHBOARD.VIEW.REPORTING_LINE","DASHBOARD.VIEW.MANAGER","EMPLOYEE.VIEW.OWN","EMPLOYEE.VIEW.REPORTING_LINE","ATTENDANCE.VIEW.OWN","ATTENDANCE.VIEW.REPORTING_LINE","ATTENDANCE.REGULARIZE.OWN","ATTENDANCE.REGULARIZE.REPORTING_LINE","LEAVE.VIEW.OWN","LEAVE.VIEW.REPORTING_LINE","LEAVE.APPLY","LEAVE.APPROVE.REPORTING_LINE","SCHEDULE.VIEW.OWN","SCHEDULE.VIEW.TEAM","SCHEDULE.REQUEST.OWN","SCHEDULE.APPROVE.REPORTING_LINE","REQUEST.VIEW.OWN","REQUEST.SUBMIT","REQUEST.APPROVE.DEPARTMENT","REIMBURSEMENT.VIEW.OWN","REIMBURSEMENT.SUBMIT","REIMBURSEMENT.APPROVE.REPORTING_LINE","DOCUMENT.VIEW.OWN","DOCUMENT.LETTER.REQUEST","TRAINING.VIEW","REWARD.VIEW","REWARD.NOMINATE","ANNOUNCEMENT.VIEW","EXIT.VIEW.OWN","EXIT.INITIATE"),
                "REPORT.ANALYTICS.VIEW", "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_PAYROLL_ADMIN"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","DASHBOARD.VIEW.FINANCE","EMPLOYEE.VIEW.OWN","EMPLOYEE.VIEW.ALL","PAYROLL.","REPORT.PAYROLL.VIEW","REPORT.HEADCOUNT.VIEW","ANNOUNCEMENT.VIEW"),
                "DOCUMENT.STUDIO.VIEW", "DOCUMENT.STUDIO.GENERATE", "REPORT.EXPORT", "REPORT.ANALYTICS.VIEW", "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_FINANCE"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","DASHBOARD.VIEW.FINANCE","EMPLOYEE.VIEW.OWN","EMPLOYEE.VIEW.DEPARTMENT","REIMBURSEMENT.VIEW.OWN","REIMBURSEMENT.VIEW.ALL","REIMBURSEMENT.PAYMENT.UPDATE","REIMBURSEMENT.REPORT.VIEW","REPORT.REIMBURSEMENT.VIEW","ANNOUNCEMENT.VIEW"),
                "REPORT.EXPORT", "REPORT.ANALYTICS.VIEW", "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_TRAINING_ADMIN"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","DASHBOARD.VIEW.TRAINING","EMPLOYEE.VIEW.OWN","EMPLOYEE.VIEW.DEPARTMENT","TRAINING.","REPORT.TRAINING.VIEW","ANNOUNCEMENT.VIEW"),
                "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_EMPLOYEE"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","ORG.MASTER.VIEW","EMPLOYEE.VIEW.OWN","ATTENDANCE.VIEW.OWN","ATTENDANCE.REGULARIZE.OWN","LEAVE.VIEW.OWN","LEAVE.APPLY","SCHEDULE.VIEW.OWN","SCHEDULE.REQUEST.OWN","REQUEST.TYPE.VIEW","REQUEST.VIEW.OWN","REQUEST.SUBMIT","REIMBURSEMENT.VIEW.OWN","REIMBURSEMENT.SUBMIT","REIMBURSEMENT.POLICY.VIEW","PAYROLL.VIEW.OWN","DOCUMENT.VIEW.OWN","DOCUMENT.LETTER.REQUEST","TRAINING.VIEW","REWARD.VIEW","REWARD.NOMINATE","ANNOUNCEMENT.VIEW","EXIT.VIEW.OWN","EXIT.INITIATE"),
                "GLOBAL.SEARCH"));
        assignRolePermissions(roles.get("ROLE_AUDITOR"), withExtra(filterPerms(perms.keySet(),
                "DASHBOARD.VIEW.OWN","EMPLOYEE.VIEW.ALL","ATTENDANCE.VIEW.ALL","LEAVE.VIEW.ALL","LEAVE.REPORT.VIEW","REQUEST.VIEW.ALL","REQUEST.REPORT.VIEW","REIMBURSEMENT.VIEW.ALL","REIMBURSEMENT.REPORT.VIEW","PAYROLL.VIEW.ALL","DOCUMENT.VIEW.ALL","TRAINING.REPORT.VIEW","REWARD.REPORT.VIEW","EXIT.VIEW.ALL","AUDIT.VIEW.ALL","REPORT."),
                "GLOBAL.SEARCH"));
        return roles;
    }

    private Set<String> withExtra(Collection<String> base, String... extra) {
        Set<String> result = new LinkedHashSet<>(base);
        result.addAll(Arrays.asList(extra));
        return result;
    }

    private Role ensureRole(String code, String name, String description, boolean systemRole) {
        Role role = roleRepository.findByCode(code).orElseGet(Role::new);
        role.setCode(code);
        role.setName(name);
        role.setDescription(description);
        role.setSystemRole(systemRole);
        role.setActive(true);
        return roleRepository.save(role);
    }

    private void assignRolePermissions(Role role, Collection<String> permissionCodes) {
        Set<String> desired = new HashSet<>(permissionCodes);
        List<RolePermission> existing = rolePermissionRepository.findByRoleId(role.getId());
        Set<Long> existingPermIds = existing.stream().map(RolePermission::getPermissionId).collect(java.util.stream.Collectors.toSet());
        for (String code : desired) {
            Permission p = permissionRepository.findByCode(code).orElse(null);
            if (p == null || existingPermIds.contains(p.getId())) continue;
            RolePermission rp = new RolePermission();
            rp.setRoleId(role.getId());
            rp.setPermissionId(p.getId());
            rolePermissionRepository.save(rp);
        }
    }

    private Set<String> filterPerms(Set<String> all, String... prefixes) {
        Set<String> out = new LinkedHashSet<>();
        for (String code : all) {
            for (String prefix : prefixes) {
                if (code.equals(prefix) || code.startsWith(prefix)) { out.add(code); break; }
            }
        }
        return out;
    }

    private void seedOrganization() {
        if (organizationProfileRepository.count() == 0) {
            OrganizationProfile org = new OrganizationProfile();
            org.setName("Acme Industries Pvt Ltd");
            org.setCode("ACME");
            org.setAddress("Plot 42, Business Park");
            org.setCity("Pune");
            org.setState("Maharashtra");
            org.setCountry("India");
            org.setPincode("411001");
            org.setPhone("+91-20-40000000");
            org.setEmail("hr@acme.local");
            org.setWebsite("https://acme.example.com");
            organizationProfileRepository.save(org);
        }
        ensureDept("HR", "Human Resources");
        ensureDept("ENG", "Engineering");
        ensureDept("FIN", "Finance");
        ensureDept("OPS", "Operations");
        ensureDept("SALES", "Sales");
        ensureDesignation("MGR", "Manager", "M2");
        ensureDesignation("TL", "Team Lead", "M1");
        ensureDesignation("SENG", "Senior Engineer", "L3");
        ensureDesignation("ENG", "Engineer", "L2");
        ensureDesignation("HRX", "HR Executive", "L2");
        ensureDesignation("ACC", "Accountant", "L2");
        ensureDesignation("ADMIN", "Administrator", "M3");
        ensureLocation("HQ", "Head Office", "Pune");
        ensureLocation("BLR", "Bangalore Branch", "Bengaluru");
        ensureEmploymentType("FULL_TIME", "Full Time");
        ensureEmploymentType("CONTRACT", "Contract");
        ensureEmploymentType("INTERN", "Intern");
        ensureEmploymentStatus("ACTIVE", "Active", true);
        ensureEmploymentStatus("PROBATION", "On Probation", true);
        ensureEmploymentStatus("NOTICE", "On Notice", true);
        ensureEmploymentStatus("EXITED", "Exited", false);

        if (shiftRepository.count() == 0) {
            shiftRepository.save(makeShift("GEN", "General", "09:30", "18:00", false));
            shiftRepository.save(makeShift("MORN", "Morning", "06:00", "14:00", false));
            shiftRepository.save(makeShift("NIGHT", "Night", "22:00", "06:00", true));
        }
        if (attendancePolicyRepository.count() == 0) {
            AttendancePolicy p = new AttendancePolicy();
            p.setName("Default Policy");
            p.setShiftStartTime("09:30");
            p.setShiftEndTime("18:00");
            p.setGraceMinutes(15);
            p.setMinWorkHours(new BigDecimal("8.0"));
            p.setWeeklyOffDays("SAT,SUN");
            p.setActive(true);
            attendancePolicyRepository.save(p);
        }
        if (holidayRepository.count() == 0) {
            int year = LocalDate.now().getYear();
            holidayRepository.save(makeHoliday("Republic Day", LocalDate.of(year, 1, 26)));
            holidayRepository.save(makeHoliday("Independence Day", LocalDate.of(year, 8, 15)));
            holidayRepository.save(makeHoliday("Gandhi Jayanti", LocalDate.of(year, 10, 2)));
        }
        if (leaveTypeRepository.count() == 0) {
            leaveTypeRepository.save(makeLeaveType("CL", "Casual Leave", 12, 0, true));
            leaveTypeRepository.save(makeLeaveType("SL", "Sick Leave", 10, 5, true));
            leaveTypeRepository.save(makeLeaveType("EL", "Earned Leave", 18, 30, true));
            leaveTypeRepository.save(makeLeaveType("LWP", "Leave Without Pay", 365, 0, false));
        }
        if (approvalStepRepository.count() == 0) {
            approvalStepRepository.save(makeStep("LEAVE", 1, "Manager Approval", "ROLE_MANAGER", "LEAVE.APPROVE.REPORTING_LINE"));
            approvalStepRepository.save(makeStep("REGULARIZATION", 1, "Manager Approval", "ROLE_MANAGER", "ATTENDANCE.REGULARIZE.REPORTING_LINE"));
            approvalStepRepository.save(makeStep("REIMBURSEMENT", 1, "Manager Approval", "ROLE_MANAGER", "REIMBURSEMENT.APPROVE.REPORTING_LINE"));
            approvalStepRepository.save(makeStep("REIMBURSEMENT", 2, "Finance Verification", "ROLE_FINANCE", "REIMBURSEMENT.PAYMENT.UPDATE"));
            approvalStepRepository.save(makeStep("HR_REQUEST", 1, "HR Review", "ROLE_HR_ADMIN", "REQUEST.APPROVE.DEPARTMENT"));
            approvalStepRepository.save(makeStep("EXIT", 1, "Manager/HR Review", "ROLE_HR_ADMIN", "EXIT.APPROVE.DEPARTMENT"));
            approvalStepRepository.save(makeStep("SHIFT_CHANGE", 1, "Manager Approval", "ROLE_MANAGER", "SCHEDULE.APPROVE.REPORTING_LINE"));
        }
        if (recognitionCategoryRepository.count() == 0) {
            recognitionCategoryRepository.save(makeRecognition("STAR", "Star Performer", 100));
            recognitionCategoryRepository.save(makeRecognition("TEAM", "Team Player", 50));
            recognitionCategoryRepository.save(makeRecognition("INNOV", "Innovation", 75));
        }
        ensureTeam("ENG-PLATFORM", "Platform Team", "ENG");
    }

    private Department ensureDept(String code, String name) {
        return departmentRepository.findAll().stream().filter(d -> code.equals(d.getCode())).findFirst().orElseGet(() -> {
            Department d = new Department(); d.setCode(code); d.setName(name); d.setActive(true); return departmentRepository.save(d);
        });
    }
    private Designation ensureDesignation(String code, String name, String grade) {
        return designationRepository.findAll().stream().filter(d -> code.equals(d.getCode())).findFirst().orElseGet(() -> {
            Designation d = new Designation(); d.setCode(code); d.setName(name); d.setGrade(grade); d.setActive(true); return designationRepository.save(d);
        });
    }
    private Location ensureLocation(String code, String name, String city) {
        return locationRepository.findAll().stream().filter(d -> code.equals(d.getCode())).findFirst().orElseGet(() -> {
            Location l = new Location(); l.setCode(code); l.setName(name); l.setCity(city); l.setState("Maharashtra"); l.setCountry("India"); l.setActive(true); return locationRepository.save(l);
        });
    }
    private void ensureEmploymentType(String code, String name) {
        if (employmentTypeRepository.findAll().stream().noneMatch(x -> code.equals(x.getCode()))) {
            EmploymentType t = new EmploymentType(); t.setCode(code); t.setName(name); t.setActive(true); employmentTypeRepository.save(t);
        }
    }
    private void ensureEmploymentStatus(String code, String name, boolean activeStatus) {
        if (employmentStatusRepository.findAll().stream().noneMatch(x -> code.equals(x.getCode()))) {
            EmploymentStatus s = new EmploymentStatus(); s.setCode(code); s.setName(name); s.setActiveStatus(activeStatus); s.setActive(true); employmentStatusRepository.save(s);
        }
    }
    private void ensureTeam(String code, String name, String deptCode) {
        if (teamRepository.findAll().stream().anyMatch(t -> code.equals(t.getCode()))) return;
        Team t = new Team(); t.setCode(code); t.setName(name);
        departmentRepository.findAll().stream().filter(d -> deptCode.equals(d.getCode())).findFirst().ifPresent(d -> t.setDepartmentId(d.getId()));
        t.setActive(true); teamRepository.save(t);
    }
    private Shift makeShift(String code, String name, String start, String end, boolean night) {
        Shift s = new Shift(); s.setCode(code); s.setName(name); s.setStartTime(start); s.setEndTime(end); s.setWorkingHours(new BigDecimal("8.5")); s.setNightShift(night); s.setActive(true); return s;
    }
    private Holiday makeHoliday(String name, LocalDate date) {
        Holiday h = new Holiday(); h.setName(name); h.setHolidayDate(date); h.setHolidayType("PUBLIC"); h.setActive(true); return h;
    }
    private LeaveType makeLeaveType(String code, String name, int max, int carry, boolean paid) {
        LeaveType t = new LeaveType(); t.setCode(code); t.setName(name); t.setMaxDaysPerYear(max); t.setCarryForwardMaxDays(carry); t.setAccrualRatePerMonth(new BigDecimal(max).divide(new BigDecimal("12"), 2, java.math.RoundingMode.HALF_UP)); t.setPaid(paid); t.setRequiresApproval(true); t.setActive(true); return t;
    }
    private ApprovalStep makeStep(String doc, int order, String name, String role, String permission) {
        ApprovalStep s = new ApprovalStep(); s.setDocumentType(doc); s.setStepOrder(order); s.setStageName(name); s.setRoleCode(role); s.setPermissionCode(permission); s.setDataScope("REPORTING_LINE"); s.setActive(true); return s;
    }
    private RecognitionCategory makeRecognition(String code, String name, int points) {
        RecognitionCategory c = new RecognitionCategory(); c.setCode(code); c.setName(name); c.setPoints(points); c.setActive(true); return c;
    }

    private void seedDemoData(Map<String, Role> roles) {
        Department hr = departmentRepository.findAll().stream().filter(d -> "HR".equals(d.getCode())).findFirst().orElse(null);
        Department eng = departmentRepository.findAll().stream().filter(d -> "ENG".equals(d.getCode())).findFirst().orElse(null);
        Department fin = departmentRepository.findAll().stream().filter(d -> "FIN".equals(d.getCode())).findFirst().orElse(null);
        Location hq = locationRepository.findAll().stream().filter(l -> "HQ".equals(l.getCode())).findFirst().orElse(null);
        Designation adminDes = designationRepository.findAll().stream().filter(d -> "ADMIN".equals(d.getCode())).findFirst().orElse(null);
        Designation mgrDes = designationRepository.findAll().stream().filter(d -> "MGR".equals(d.getCode())).findFirst().orElse(null);
        Designation engDes = designationRepository.findAll().stream().filter(d -> "ENG".equals(d.getCode())).findFirst().orElse(null);
        Designation hrxDes = designationRepository.findAll().stream().filter(d -> "HRX".equals(d.getCode())).findFirst().orElse(null);
        Designation accDes = designationRepository.findAll().stream().filter(d -> "ACC".equals(d.getCode())).findFirst().orElse(null);

        Employee adminEmp = ensureEmployee("EMP-0001", "System", "Admin", "admin@acme.local", hr, adminDes, hq, null, "ACTIVE");
        Employee hrEmp = ensureEmployee("EMP-0002", "Priya", "Sharma", "hr@acme.local", hr, hrxDes, hq, adminEmp.getId(), "ACTIVE");
        Employee managerEmp = ensureEmployee("EMP-0003", "Rahul", "Mehta", "manager@acme.local", eng, mgrDes, hq, adminEmp.getId(), "ACTIVE");
        Employee emp = ensureEmployee("EMP-0004", "Anita", "Desai", "employee@acme.local", eng, engDes, hq, managerEmp.getId(), "ACTIVE");
        Employee financeEmp = ensureEmployee("EMP-0005", "Vikram", "Iyer", "finance@acme.local", fin, accDes, hq, adminEmp.getId(), "ACTIVE");
        Employee payrollEmp = ensureEmployee("EMP-0006", "Neha", "Kulkarni", "payroll@acme.local", fin, accDes, hq, adminEmp.getId(), "ACTIVE");

        Team platform = teamRepository.findAll().stream().filter(t -> "ENG-PLATFORM".equals(t.getCode())).findFirst().orElse(null);
        if (platform != null && platform.getManagerEmployeeId() == null) {
            platform.setManagerEmployeeId(managerEmp.getId());
            teamRepository.save(platform);
        }
        if (emp.getTeamId() == null && platform != null) { emp.setTeamId(platform.getId()); employeeRepository.save(emp); }
        if (managerEmp.getTeamId() == null && platform != null) { managerEmp.setTeamId(platform.getId()); employeeRepository.save(managerEmp); }

        ensureAccount("admin", "admin@acme.local", "System Admin", adminEmp, roles.get("ROLE_ADMIN"));
        ensureAccount("hradmin", "hr@acme.local", "Priya Sharma", hrEmp, roles.get("ROLE_HR_ADMIN"));
        ensureAccount("manager", "manager@acme.local", "Rahul Mehta", managerEmp, roles.get("ROLE_MANAGER"));
        ensureAccount("employee", "employee@acme.local", "Anita Desai", emp, roles.get("ROLE_EMPLOYEE"));
        ensureAccount("finance", "finance@acme.local", "Vikram Iyer", financeEmp, roles.get("ROLE_FINANCE"));
        ensureAccount("payroll", "payroll@acme.local", "Neha Kulkarni", payrollEmp, roles.get("ROLE_PAYROLL_ADMIN"));

        seedLeaveBalances(List.of(adminEmp, hrEmp, managerEmp, emp, financeEmp, payrollEmp));
        seedSampleContent();
    }

    private Employee ensureEmployee(String code, String first, String last, String email, Department dept, Designation des, Location loc, Long managerId, String status) {
        Employee e = employeeRepository.findByEmployeeCode(code).orElseGet(Employee::new);
        e.setEmployeeCode(code);
        e.setFirstName(first);
        e.setLastName(last);
        e.setFullName(first + " " + last);
        e.setWorkEmail(email);
        e.setJoiningDate(e.getJoiningDate() == null ? LocalDate.now().minusMonths(6) : e.getJoiningDate());
        e.setEmploymentType("FULL_TIME");
        e.setEmploymentStatus(status);
        if (dept != null) e.setDepartmentId(dept.getId());
        if (des != null) e.setDesignationId(des.getId());
        if (loc != null) e.setLocationId(loc.getId());
        e.setReportingManagerId(managerId);
        e.setActive(true);
        return employeeRepository.save(e);
    }

    private void ensureAccount(String username, String email, String fullName, Employee employee, Role role) {
        UserAccount account = userAccountRepository.findByUsername(username).orElseGet(UserAccount::new);
        account.setUsername(username);
        account.setEmail(email);
        account.setFullName(fullName);
        account.setEmployeeId(employee != null ? employee.getId() : null);
        if (account.getPasswordHash() == null || account.getPasswordHash().isBlank()) {
            account.setPasswordHash(passwordEncoder.encode(defaultPassword));
        }
        account.setActive(true);
        account.setPasswordChangeRequired(false);
        UserAccount saved = userAccountRepository.save(account);
        if (role != null && userRoleRepository.findByUserIdAndRoleId(saved.getId(), role.getId()).isEmpty()) {
            UserRole ur = new UserRole();
            ur.setUserId(saved.getId());
            ur.setRoleId(role.getId());
            ur.setEffectiveFrom(LocalDate.now().minusYears(1));
            userRoleRepository.save(ur);
        }
    }

    private void seedLeaveBalances(List<Employee> employees) {
        int year = LocalDate.now().getYear();
        for (Employee e : employees) {
            for (LeaveType t : leaveTypeRepository.findAll()) {
                boolean exists = leaveBalanceRepository.findByEmployeeIdAndLeaveTypeIdAndYear(e.getId(), t.getId(), year).isPresent();
                if (exists) continue;
                LeaveBalance b = new LeaveBalance();
                b.setEmployeeId(e.getId());
                b.setLeaveTypeId(t.getId());
                b.setYear(year);
                b.setEntitlement(BigDecimal.valueOf(t.getMaxDaysPerYear()));
                b.setAccrued(BigDecimal.ZERO);
                b.setUsed(BigDecimal.ZERO);
                b.setPending(BigDecimal.ZERO);
                b.setCarriedForward(BigDecimal.ZERO);
                b.setAdjusted(BigDecimal.ZERO);
                b.setActive(true);
                leaveBalanceRepository.save(b);
            }
        }
    }

    private void seedSampleContent() {
        if (announcementRepository.count() == 0) {
            Announcement a = new Announcement();
            a.setTitle("Welcome to the HRMS Portal");
            a.setContent("This portal centralizes HR operations, approvals, payroll, learning, and employee self-service. Please keep your profile and documents up to date.");
            a.setCategory("GENERAL");
            a.setTargetAudience("ALL");
            a.setPublished(true);
            a.setPublishAt(LocalDateTime.now().minusDays(1));
            a.setPinned(true);
            a.setActive(true);
            announcementRepository.save(a);
        }
        if (courseRepository.count() == 0) {
            Course c = new Course();
            c.setCode("HR-ONB-001");
            c.setTitle("Employee Onboarding & Workplace Policies");
            c.setDescription("Overview of workplace policies, code of conduct, leave/attendance process, and HR contacts.");
            c.setCategory("Onboarding");
            c.setDurationHours(2);
            c.setMode("ONLINE");
            c.setMandatory(true);
            c.setPassingScore(70);
            c.setStatus("PUBLISHED");
            c.setActive(true);
            courseRepository.save(c);
        }
    }
}
