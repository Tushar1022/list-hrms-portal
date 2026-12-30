package com.hrms.globalsearch;

import com.hrms.announcement.Announcement;
import com.hrms.announcement.AnnouncementRepository;
import com.hrms.announcement.AnnouncementService;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.exitmanagement.ExitRequestRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import com.hrms.leave.LeaveType;
import com.hrms.leave.LeaveTypeRepository;
import com.hrms.organization.Department;
import com.hrms.organization.DepartmentRepository;
import com.hrms.organization.Designation;
import com.hrms.organization.DesignationRepository;
import com.hrms.organization.Holiday;
import com.hrms.organization.HolidayRepository;
import com.hrms.organization.Location;
import com.hrms.organization.LocationRepository;
import com.hrms.payroll.PayrollPeriod;
import com.hrms.payroll.PayrollPeriodRepository;
import com.hrms.reimbursement.ExpenseCategory;
import com.hrms.reimbursement.ExpenseCategoryRepository;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.reimbursement.ExpenseClaimRepository;
import com.hrms.request.HRRequest;
import com.hrms.request.HRRequestRepository;
import com.hrms.request.RequestType;
import com.hrms.request.RequestTypeRepository;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.training.CourseRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class GlobalSearchService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final LocationRepository locationRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final ExpenseCategoryRepository expenseCategoryRepository;
    private final HRRequestRepository hrRequestRepository;
    private final RequestTypeRepository requestTypeRepository;
    private final AnnouncementService announcementService;
    private final AnnouncementRepository announcementRepository;
    private final CourseRepository courseRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;
    private final ExitRequestRepository exitRequestRepository;
    private final HolidayRepository holidayRepository;
    private final PayrollPeriodRepository payrollPeriodRepository;
    private final DataScopeHelper dataScopeHelper;

    public GlobalSearchService(EmployeeRepository employeeRepository,
                               DepartmentRepository departmentRepository,
                               DesignationRepository designationRepository,
                               LocationRepository locationRepository,
                               LeaveRequestRepository leaveRequestRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               ExpenseClaimRepository expenseClaimRepository,
                               ExpenseCategoryRepository expenseCategoryRepository,
                               HRRequestRepository hrRequestRepository,
                               RequestTypeRepository requestTypeRepository,
                               AnnouncementService announcementService,
                               AnnouncementRepository announcementRepository,
                               CourseRepository courseRepository,
                               CourseAssignmentRepository courseAssignmentRepository,
                               ExitRequestRepository exitRequestRepository,
                               HolidayRepository holidayRepository,
                               PayrollPeriodRepository payrollPeriodRepository,
                               DataScopeHelper dataScopeHelper) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.locationRepository = locationRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.expenseClaimRepository = expenseClaimRepository;
        this.expenseCategoryRepository = expenseCategoryRepository;
        this.hrRequestRepository = hrRequestRepository;
        this.requestTypeRepository = requestTypeRepository;
        this.announcementService = announcementService;
        this.announcementRepository = announcementRepository;
        this.courseRepository = courseRepository;
        this.courseAssignmentRepository = courseAssignmentRepository;
        this.exitRequestRepository = exitRequestRepository;
        this.holidayRepository = holidayRepository;
        this.payrollPeriodRepository = payrollPeriodRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    public List<Map<String, Object>> search(String q, int limit) {
        String query = normalizeQuery(q);
        if (query.isEmpty()) return List.of();
        int capped = Math.max(1, Math.min(100, limit <= 0 ? 20 : limit));
        List<Map<String, Object>> results = collect(query, true);
        return topSorted(results, capped);
    }

    public List<Map<String, Object>> quick(String q, int limit) {
        String query = normalizeQuery(q);
        int capped = Math.max(1, Math.min(50, limit <= 0 ? 8 : limit));
        List<Map<String, Object>> results = collect(query, false);
        return topSorted(results, capped);
    }

    public List<Map<String, Object>> calendar(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate start = from != null ? from : today.minusDays(30);
        LocalDate end = to != null ? to : today.plusDays(60);
        if (start.isAfter(end)) {
            LocalDate tmp = start;
            start = end;
            end = tmp;
        }
        if (ChronoUnit.DAYS.between(start, end) > 366) {
            end = start.plusDays(366);
        }

        List<Map<String, Object>> events = new ArrayList<>();
        UserPrincipal principal = UserDetailsServiceImpl.current();
        Map<Long, Employee> employees = employeeMap();

        for (Holiday h : holidayRepository.findAll()) {
            if (!h.isActive() || h.getHolidayDate() == null) continue;
            if (h.getHolidayDate().isBefore(start) || h.getHolidayDate().isAfter(end)) continue;
            events.add(event("HOLIDAY-" + h.getId(), "HOLIDAY", "Holiday",
                    safe(h.getName(), "Holiday"),
                    safe(h.getHolidayType(), "Holiday") + (h.isOptional() ? " • Optional" : ""),
                    h.getHolidayDate(), h.getHolidayDate(), h.getHolidayDate(), "/org/holidays"));
        }

        Set<Long> leaveScope = scopedIds("LEAVE.VIEW.OWN");
        Map<Long, String> leaveTypeNames = new HashMap<>();
        for (LeaveType lt : leaveTypeRepository.findAll()) {
            leaveTypeNames.put(lt.getId(), lt.getName());
        }
        for (LeaveRequest r : leaveRequestRepository.findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                List.of("APPROVED"), end, start)) {
            if (!inScope(leaveScope, r.getEmployeeId())) continue;
            LocalDate s = r.getStartDate() != null ? r.getStartDate() : start;
            LocalDate e = r.getEndDate() != null ? r.getEndDate() : s;
            if (e.isBefore(start) || s.isAfter(end)) continue;
            String empName = employeeName(employees.get(r.getEmployeeId()));
            String typeName = safe(leaveTypeNames.get(r.getLeaveTypeId()), "Leave");
            LocalDate eventDate = s.isBefore(start) ? start : s;
            String url = r.getEmployeeId() != null && r.getEmployeeId().equals(principal.getEmployeeId()) ? "/self/leave" : "/leave";
            events.add(event("LEAVE-" + r.getId(), "LEAVE", "Leave",
                    empName + " – " + typeName,
                    s + " to " + e + " • Approved",
                    eventDate, s, e, url));
        }

        for (Announcement a : visibleAnnouncements()) {
            if (a.getPublishAt() == null) continue;
            LocalDate d = a.getPublishAt().toLocalDate();
            if (d.isBefore(start) || d.isAfter(end)) continue;
            events.add(event("ANNOUNCEMENT-" + a.getId(), "ANNOUNCEMENT", "Announcement",
                    safe(a.getTitle(), "Announcement"),
                    safe(a.getCategory(), "GENERAL"), d, d, d, "/announcements"));
        }

        for (PayrollPeriod p : payrollPeriodRepository.findAll()) {
            if (!p.isActive()) continue;
            LocalDate payDate = p.getEndDate() != null ? p.getEndDate() : p.getStartDate();
            if (payDate == null || payDate.isBefore(start) || payDate.isAfter(end)) continue;
            String label = p.getName() != null && !p.getName().isBlank() ? p.getName()
                    : String.format("%04d-%02d", p.getYear(), p.getMonth());
            events.add(event("PAYROLL-" + p.getId(), "PAYROLL", "Payroll",
                    "Payroll Pay Date – " + label,
                    "Status: " + safe(p.getStatus(), "OPEN"), payDate, payDate, payDate, "/payroll"));
        }

        Set<Long> trainingScope;
        if (principal.hasPermission("TRAINING.REPORT.VIEW")) {
            trainingScope = scopedIds("EMPLOYEE.VIEW.OWN");
        } else {
            trainingScope = principal.getEmployeeId() != null ? Set.of(principal.getEmployeeId()) : Set.of();
        }
        Map<Long, String> courseTitles = new HashMap<>();
        for (Course c : courseRepository.findAll()) {
            courseTitles.put(c.getId(), c.getTitle());
        }
        for (CourseAssignment a : courseAssignmentRepository.findAll()) {
            if (a.getDueDate() == null || a.getDueDate().isBefore(start) || a.getDueDate().isAfter(end)) continue;
            if (!inScope(trainingScope, a.getEmployeeId())) continue;
            String courseTitle = safe(courseTitles.get(a.getCourseId()), "Course #" + a.getCourseId());
            String empName = employeeName(employees.get(a.getEmployeeId()));
            events.add(event("TRAINING-" + a.getId(), "TRAINING", "Training",
                    "Training Due – " + courseTitle,
                    empName + " • " + safe(a.getStatus(), "ASSIGNED"),
                    a.getDueDate(), a.getDueDate(), a.getDueDate(), "/self/training"));
        }

        Set<Long> exitScope = scopedIds("EXIT.VIEW.OWN");
        for (ExitRequest x : exitRequestRepository.findAll()) {
            if (x.getLastWorkingDate() == null || x.getLastWorkingDate().isBefore(start) || x.getLastWorkingDate().isAfter(end)) continue;
            if (!inScope(exitScope, x.getEmployeeId())) continue;
            String st = x.getStatus() == null ? "" : x.getStatus().toUpperCase(Locale.ROOT);
            if (st.equals("REJECTED") || st.equals("CANCELLED") || st.equals("CANCELED")) continue;
            String empName = employeeName(employees.get(x.getEmployeeId()));
            events.add(event("EXIT-" + x.getId(), "EXIT", "Exit",
                    empName + " – Last Working Day",
                    safe(x.getStatus(), "SUBMITTED"),
                    x.getLastWorkingDate(), x.getLastWorkingDate(), x.getLastWorkingDate(), "/exit"));
        }

        events.sort(Comparator
                .comparing((Map<String, Object> m) -> (LocalDate) m.get("date"))
                .thenComparing(m -> String.valueOf(m.get("type"))));
        return events;
    }

    private List<Map<String, Object>> collect(String query, boolean full) {
        List<Map<String, Object>> out = new ArrayList<>();
        UserPrincipal principal = UserDetailsServiceImpl.current();

        Map<Long, Employee> employeeById = employeeMap();
        Map<Long, Department> deptById = new HashMap<>();
        for (Department d : departmentRepository.findAll()) deptById.put(d.getId(), d);
        Map<Long, Designation> desById = new HashMap<>();
        for (Designation d : designationRepository.findAll()) desById.put(d.getId(), d);

        Set<Long> empScope = scopedIds("EMPLOYEE.VIEW.OWN");
        for (Employee e : employeeById.values()) {
            if (!e.isActive() || !inScope(empScope, e.getId())) continue;
            String code = safe(e.getEmployeeCode(), "");
            String name = employeeName(e);
            String email = safe(e.getWorkEmail(), "");
            int score = bestScore(query, 40,
                    new String[]{code, name, email},
                    new String[]{safe(e.getFirstName(), ""), safe(e.getLastName(), "")});
            if (score == 0) continue;
            String dept = e.getDepartmentId() != null && deptById.get(e.getDepartmentId()) != null
                    ? deptById.get(e.getDepartmentId()).getName() : null;
            String des = e.getDesignationId() != null && desById.get(e.getDesignationId()) != null
                    ? desById.get(e.getDesignationId()).getName() : null;
            String subtitle = joinParts(" • ", code, dept, des);
            out.add(item("EMPLOYEE", "Employees", e.getId(), name, subtitle, "/employees/" + e.getId(), score));
        }

        for (Department d : deptById.values()) {
            if (!d.isActive()) continue;
            int score = bestScore(query, 40,
                    new String[]{safe(d.getCode(), ""), safe(d.getName(), "")},
                    new String[]{safe(d.getDescription(), "")});
            if (score == 0) continue;
            out.add(item("DEPARTMENT", "Departments", d.getId(), safe(d.getName(), d.getCode()),
                    safe(d.getCode(), ""), "/org/departments", score));
        }

        for (Designation d : desById.values()) {
            if (!d.isActive()) continue;
            int score = bestScore(query, 40,
                    new String[]{safe(d.getCode(), ""), safe(d.getName(), "")},
                    new String[]{safe(d.getGrade(), "")});
            if (score == 0) continue;
            String sub = d.getGrade() != null && !d.getGrade().isBlank()
                    ? safe(d.getCode(), "") + " • Grade " + d.getGrade() : safe(d.getCode(), "");
            out.add(item("DESIGNATION", "Designations", d.getId(), safe(d.getName(), d.getCode()),
                    sub, "/org/designations", score));
        }

        for (Location l : locationRepository.findAll()) {
            if (!l.isActive()) continue;
            int score = bestScore(query, 40,
                    new String[]{safe(l.getCode(), ""), safe(l.getName(), "")},
                    new String[]{safe(l.getCity(), ""), safe(l.getState(), "")});
            if (score == 0) continue;
            String sub = joinParts(" • ", safe(l.getCode(), ""), safe(l.getCity(), ""));
            out.add(item("LOCATION", "Locations", l.getId(), safe(l.getName(), l.getCode()),
                    sub, "/org/locations", score));
        }

        for (Course c : courseRepository.findAll()) {
            if (!c.isActive()) continue;
            if (!"PUBLISHED".equalsIgnoreCase(c.getStatus()) && !principal.hasPermission("TRAINING.COURSE.MANAGE")) continue;
            int score = bestScore(query, 35,
                    new String[]{safe(c.getCode(), ""), safe(c.getTitle(), "")},
                    new String[]{safe(c.getCategory(), ""), safe(c.getDescription(), "")});
            if (score == 0) continue;
            out.add(item("COURSE", "Courses", c.getId(), safe(c.getTitle(), c.getCode()),
                    joinParts(" • ", safe(c.getCategory(), ""), safe(c.getMode(), "")),
                    "/training", score));
        }

        if (!full) return out;

        Map<Long, String> leaveTypeNames = new HashMap<>();
        for (LeaveType lt : leaveTypeRepository.findAll()) leaveTypeNames.put(lt.getId(), lt.getName());
        Set<Long> leaveScope = scopedIds("LEAVE.VIEW.OWN");
        for (LeaveRequest r : leaveRequestRepository.findAll()) {
            if (!inScope(leaveScope, r.getEmployeeId())) continue;
            String typeName = safe(leaveTypeNames.get(r.getLeaveTypeId()), "Leave");
            String empName = employeeName(employeeById.get(r.getEmployeeId()));
            int score = bestScore(query, 35,
                    new String[]{typeName, safe(r.getStatus(), ""), empName,
                            safe(employeeById.get(r.getEmployeeId()) != null ? employeeById.get(r.getEmployeeId()).getEmployeeCode() : "", "")},
                    new String[]{"leave request", "leave"});
            if (score == 0) continue;
            String dates = r.getStartDate() != null ? r.getStartDate().toString() : "Open";
            if (r.getEndDate() != null) dates += " to " + r.getEndDate();
            String url = r.getEmployeeId() != null && r.getEmployeeId().equals(principal.getEmployeeId()) ? "/self/leave" : "/leave";
            out.add(item("LEAVE_REQUEST", "Leave Requests", r.getId(),
                    typeName + " – " + empName,
                    dates + " • " + safe(r.getStatus(), "PENDING"), url, score));
        }

        Map<Long, String> categoryNames = new HashMap<>();
        for (ExpenseCategory c : expenseCategoryRepository.findAll()) categoryNames.put(c.getId(), c.getName());
        Set<Long> claimScope = scopedIds("REIMBURSEMENT.VIEW.OWN");
        for (ExpenseClaim c : expenseClaimRepository.findAll()) {
            if (!inScope(claimScope, c.getEmployeeId())) continue;
            String cat = safe(categoryNames.get(c.getCategoryId()), "Expense");
            Employee emp = employeeById.get(c.getEmployeeId());
            String empName = employeeName(emp);
            String code = emp != null ? safe(emp.getEmployeeCode(), "") : "";
            int score = bestScore(query, 40,
                    new String[]{safe(c.getClaimNumber(), ""), safe(c.getTitle(), ""), cat, safe(c.getStatus(), ""), empName, code},
                    new String[]{"expense", "claim", "reimbursement"});
            if (score == 0) continue;
            String title = (c.getClaimNumber() != null && !c.getClaimNumber().isBlank() ? c.getClaimNumber() + " – " : "")
                    + safe(c.getTitle(), "Expense Claim");
            String url = c.getEmployeeId() != null && c.getEmployeeId().equals(principal.getEmployeeId()) ? "/self/claims" : "/reimbursements";
            out.add(item("EXPENSE_CLAIM", "Expense Claims", c.getId(), title,
                    joinParts(" • ", cat, safe(c.getStatus(), "")), url, score));
        }

        Map<Long, String> reqTypeNames = new HashMap<>();
        for (RequestType t : requestTypeRepository.findAll()) reqTypeNames.put(t.getId(), t.getName());
        Set<Long> reqScope = scopedIds("REQUEST.VIEW.OWN");
        for (HRRequest r : hrRequestRepository.findAll()) {
            if (!inScope(reqScope, r.getEmployeeId())) continue;
            String typeName = safe(reqTypeNames.get(r.getRequestTypeId()), "HR Request");
            String emp = employeeById.get(r.getEmployeeId()) != null ? employeeName(employeeById.get(r.getEmployeeId())) : "";
            int score = bestScore(query, 35,
                    new String[]{safe(r.getSubject(), ""), typeName, safe(r.getStatus(), ""), emp},
                    new String[]{"request", "hr request"});
            if (score == 0) continue;
            String url = r.getEmployeeId() != null && r.getEmployeeId().equals(principal.getEmployeeId()) ? "/self/requests" : "/requests";
            out.add(item("HR_REQUEST", "HR Requests", r.getId(),
                    safe(r.getSubject(), typeName + " #" + r.getId()),
                    joinParts(" • ", typeName, safe(r.getStatus(), ""), safe(r.getPriority(), "")), url, score));
        }

        for (Announcement a : visibleAnnouncements()) {
            int score = bestScore(query, 35,
                    new String[]{safe(a.getTitle(), ""), safe(a.getCategory(), "")},
                    new String[]{safe(a.getContent(), "")});
            if (score == 0) continue;
            out.add(item("ANNOUNCEMENT", "Announcements", a.getId(), safe(a.getTitle(), "Announcement"),
                    safe(a.getCategory(), "GENERAL"), "/announcements", score));
        }

        Set<Long> exitScope = scopedIds("EXIT.VIEW.OWN");
        for (ExitRequest x : exitRequestRepository.findAll()) {
            if (!inScope(exitScope, x.getEmployeeId())) continue;
            String empName = employeeName(employeeById.get(x.getEmployeeId()));
            String code = employeeById.get(x.getEmployeeId()) != null ? safe(employeeById.get(x.getEmployeeId()).getEmployeeCode(), "") : "";
            int score = bestScore(query, 30,
                    new String[]{empName, code, safe(x.getStatus(), "")},
                    new String[]{"exit", "resignation", "offboarding"});
            if (score == 0) continue;
            String sub = safe(x.getStatus(), "SUBMITTED")
                    + (x.getLastWorkingDate() != null ? " • Last working day " + x.getLastWorkingDate() : "");
            out.add(item("EXIT_REQUEST", "Exit Requests", x.getId(),
                    empName + " – Exit Request", sub, "/exit", score));
        }

        return out;
    }

    private List<Map<String, Object>> topSorted(List<Map<String, Object>> results, int limit) {
        results.sort(Comparator
                .comparingInt((Map<String, Object> m) -> ((Number) m.get("score")).intValue()).reversed()
                .thenComparing(m -> String.valueOf(m.get("title")), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(m -> String.valueOf(m.get("category"))));
        return results.size() > limit ? new ArrayList<>(results.subList(0, limit)) : results;
    }

    private List<Announcement> visibleAnnouncements() {
        try {
            return announcementService.visible();
        } catch (RuntimeException ex) {
            LocalDateTime now = LocalDateTime.now();
            List<Announcement> list = new ArrayList<>();
            for (Announcement a : announcementRepository.findByActiveTrueAndPublishedTrueOrderByPinnedDescPublishAtDesc()) {
                if (!a.isActive() || !a.isPublished()) continue;
                if (a.getPublishAt() != null && a.getPublishAt().isAfter(now)) continue;
                if (a.getExpiresAt() != null && !a.getExpiresAt().isAfter(now)) continue;
                list.add(a);
            }
            return list;
        }
    }

    private Map<Long, Employee> employeeMap() {
        Map<Long, Employee> map = new HashMap<>();
        for (Employee e : employeeRepository.findAll()) map.put(e.getId(), e);
        return map;
    }

    private Set<Long> scopedIds(String permissionCode) {
        Set<Long> allowed = dataScopeHelper.allowedEmployeeIds(permissionCode);
        if (allowed == null) return null;
        Set<Long> result = new HashSet<>(allowed);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (principal.getEmployeeId() != null) result.add(principal.getEmployeeId());
        return result;
    }

    private boolean inScope(Set<Long> allowed, Long employeeId) {
        return allowed == null || (employeeId != null && allowed.contains(employeeId));
    }

    private Map<String, Object> item(String category, String label, Long id, String title,
                                    String subtitle, String url, int score) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("category", category);
        m.put("label", label);
        m.put("id", id);
        m.put("title", title);
        m.put("subtitle", subtitle != null ? subtitle : "");
        m.put("url", url);
        m.put("score", score);
        return m;
    }

    private Map<String, Object> event(String id, String type, String category, String title, String subtitle,
                                      LocalDate date, LocalDate startDate, LocalDate endDate, String url) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("type", type);
        m.put("category", category);
        m.put("title", title);
        m.put("subtitle", subtitle != null ? subtitle : "");
        m.put("date", date);
        m.put("startDate", startDate);
        m.put("endDate", endDate);
        m.put("url", url);
        m.put("allDay", true);
        return m;
    }

    private int bestScore(String query, int secondaryScore, String[] primaryFields, String[] secondaryFields) {
        int best = 0;
        for (String f : primaryFields) {
            if (f == null || f.isEmpty()) continue;
            String fl = f.toLowerCase(Locale.ROOT);
            if (fl.equals(query)) best = Math.max(best, 100);
            else if (fl.startsWith(query)) best = Math.max(best, 85);
            else if ((" " + fl).contains(" " + query)) best = Math.max(best, 72);
            else if (fl.contains(query)) best = Math.max(best, 60);
        }
        if (best == 0 && secondaryFields != null) {
            for (String f : secondaryFields) {
                if (f == null || f.isEmpty()) continue;
                if (f.toLowerCase(Locale.ROOT).contains(query)) {
                    best = Math.max(best, secondaryScore);
                    break;
                }
            }
        }
        return best;
    }

    private String normalizeQuery(String q) {
        String s = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return s.length() > 120 ? s.substring(0, 120) : s;
    }

    private String employeeName(Employee e) {
        if (e == null) return "Employee";
        if (e.getFullName() != null && !e.getFullName().isBlank()) return e.getFullName().trim();
        String n = ((safe(e.getFirstName(), "") + " " + safe(e.getLastName(), "")).trim());
        if (!n.isEmpty()) return n;
        return safe(e.getEmployeeCode(), "Employee #" + e.getId());
    }

    private String safe(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim();
    }

    private String joinParts(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isBlank()) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(p.trim());
        }
        return sb.toString();
    }
}
