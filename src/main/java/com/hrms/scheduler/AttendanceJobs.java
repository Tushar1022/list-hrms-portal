package com.hrms.scheduler;

import com.hrms.attendance.AttendancePolicy;
import com.hrms.attendance.AttendancePolicyRepository;
import com.hrms.attendance.AttendanceRecord;
import com.hrms.attendance.AttendanceRecordRepository;
import com.hrms.attendance.PunchEvent;
import com.hrms.attendance.PunchEventRepository;
import com.hrms.attendance.RegularizationRequest;
import com.hrms.attendance.RegularizationRequestRepository;
import com.hrms.employee.Employee;
import com.hrms.organization.Holiday;
import com.hrms.organization.HolidayRepository;
import com.hrms.leave.LeaveRequest;
import com.hrms.leave.LeaveRequestRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AttendanceJobs {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> ACTIVE_LEAVE_STATUSES = Set.of("APPROVED", "PENDING");
    private static final Set<String> LOCKED_SOURCES = Set.of("MANUAL", "REGULARIZED", "REGULARIZATION");

    private final AttendanceRecordRepository attendanceRepo;
    private final PunchEventRepository punchRepo;
    private final AttendancePolicyRepository policyRepo;
    private final RegularizationRequestRepository regularizationRepo;
    private final LeaveRequestRepository leaveRequestRepo;
    private final HolidayRepository holidayRepo;
    private final SchedulerSupport support;

    @Value("${app.scheduler.absentee.lookback-days:7}")
    private int absenteeLookbackDays = 7;

    public AttendanceJobs(AttendanceRecordRepository attendanceRepo,
                          PunchEventRepository punchRepo,
                          AttendancePolicyRepository policyRepo,
                          RegularizationRequestRepository regularizationRepo,
                          LeaveRequestRepository leaveRequestRepo,
                          HolidayRepository holidayRepo,
                          SchedulerSupport support) {
        this.attendanceRepo = attendanceRepo;
        this.punchRepo = punchRepo;
        this.policyRepo = policyRepo;
        this.regularizationRepo = regularizationRepo;
        this.leaveRequestRepo = leaveRequestRepo;
        this.holidayRepo = holidayRepo;
        this.support = support;
    }

    @Transactional
    public int markAbsentees() {
        LocalDate today = LocalDate.now();
        AttendancePolicy policy = policyRepo.findFirstByActiveTrueOrderByIdAsc().orElse(null);
        Set<String> weeklyOff = weeklyOffDays(policy);
        Set<LocalDate> holidays = holidayRepo.findAll().stream()
                .filter(Holiday::isActive)
                .filter(h -> !h.isOptional())
                .map(Holiday::getHolidayDate)
                .filter(date -> date != null && !date.isBefore(today.minusDays(Math.max(1, absenteeLookbackDays)))
                        && !date.isAfter(today))
                .collect(Collectors.toSet());
        List<Employee> employees = support.activeEmployees();
        if (employees.isEmpty()) return 0;

        int lookback = Math.min(31, Math.max(1, absenteeLookbackDays));
        int marked = 0;
        for (int offset = 1; offset <= lookback; offset++) {
            LocalDate date = today.minusDays(offset);
            if (weeklyOff.contains(date.getDayOfWeek().name()) || holidays.contains(date)) continue;

            Set<Long> existing = attendanceRepo.findByAttendanceDate(date).stream()
                    .map(AttendanceRecord::getEmployeeId)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());
            LocalDateTime from = date.atStartOfDay();
            LocalDateTime to = date.plusDays(1).atStartOfDay();
            Set<Long> punched = punchRepo.findAll((r, q, cb) -> cb.between(r.get("punchTime"), from, to)).stream()
                    .map(PunchEvent::getEmployeeId)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());
            Set<Long> onLeave = leaveRequestRepo
                    .findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(ACTIVE_LEAVE_STATUSES, date, date)
                    .stream()
                    .map(LeaveRequest::getEmployeeId)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());
            Set<Long> regularized = regularizationRepo.findByStatus("APPROVED").stream()
                    .filter(req -> date.equals(req.getAttendanceDate()))
                    .map(RegularizationRequest::getEmployeeId)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());

            for (Employee emp : employees) {
                Long employeeId = emp.getId();
                if (employeeId == null || existing.contains(employeeId) || punched.contains(employeeId)
                        || onLeave.contains(employeeId) || regularized.contains(employeeId)) {
                    continue;
                }
                AttendanceRecord record = new AttendanceRecord();
                record.setEmployeeId(employeeId);
                record.setAttendanceDate(date);
                record.setStatus("ABSENT");
                record.setWorkHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                record.setLateMinutes(0);
                record.setEarlyDepartureMinutes(0);
                record.setSource("AUTO_ABSENTEE");
                record.setRemarks("Auto-marked absent: no punch or approved leave found");
                attendanceRepo.save(record);
                marked++;
            }
        }
        return marked;
    }

    @Transactional
    public int reconcileDaily() {
        LocalDate date = LocalDate.now().minusDays(1);
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        AttendancePolicy policy = policyRepo.findFirstByActiveTrueOrderByIdAsc().orElse(null);
        LocalTime shiftStart = parseTime(policy == null ? null : policy.getShiftStartTime(), LocalTime.of(9, 0));
        LocalTime shiftEnd = parseTime(policy == null ? null : policy.getShiftEndTime(), LocalTime.of(18, 0));
        int grace = policy == null ? 0 : Math.max(0, policy.getGraceMinutes());
        BigDecimal minHours = policy == null ? null : policy.getMinWorkHours();

        Map<Long, List<PunchEvent>> byEmployee = punchRepo
                .findAll((r, q, cb) -> cb.between(r.get("punchTime"), from, to)).stream()
                .filter(p -> p.getEmployeeId() != null && p.getPunchTime() != null)
                .collect(Collectors.groupingBy(PunchEvent::getEmployeeId));

        Map<Long, Employee> employees = support.employeeMap();
        int processed = 0;
        for (Map.Entry<Long, List<PunchEvent>> entry : byEmployee.entrySet()) {
            Long employeeId = entry.getKey();
            Employee emp = employees.get(employeeId);
            if (emp == null || !emp.isActive()) continue;
            List<PunchEvent> punches = entry.getValue().stream()
                    .sorted(Comparator.comparing(PunchEvent::getPunchTime))
                    .toList();
            LocalDateTime checkIn = punches.get(0).getPunchTime();
            LocalDateTime checkOut = punches.size() > 1 ? punches.get(punches.size() - 1).getPunchTime() : null;

            AttendanceRecord record = attendanceRepo.findByEmployeeIdAndAttendanceDate(employeeId, date)
                    .orElseGet(AttendanceRecord::new);
            if (record.getId() != null && LOCKED_SOURCES.contains(SchedulerSupport.statusOf(record.getSource()))) {
                continue;
            }
            record.setEmployeeId(employeeId);
            record.setAttendanceDate(date);
            record.setCheckIn(checkIn);
            record.setCheckOut(checkOut);
            record.setStatus("PRESENT");
            record.setSource("PUNCH_RECONCILED");

            long lateMinutes = 0;
            LocalTime expectedStart = shiftStart.plusMinutes(grace);
            if (checkIn.toLocalTime().isAfter(expectedStart)) {
                lateMinutes = ChronoUnit.MINUTES.between(expectedStart, checkIn.toLocalTime());
            }
            long earlyDeparture = 0;
            BigDecimal hours = null;
            if (checkOut != null) {
                long totalMinutes = Math.max(0L, ChronoUnit.MINUTES.between(checkIn, checkOut));
                hours = BigDecimal.valueOf(totalMinutes)
                        .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
                if (checkOut.toLocalTime().isBefore(shiftEnd)) {
                    earlyDeparture = ChronoUnit.MINUTES.between(checkOut.toLocalTime(), shiftEnd);
                }
            }
            record.setLateMinutes((int) Math.min(Integer.MAX_VALUE, lateMinutes));
            record.setEarlyDepartureMinutes((int) Math.min(Integer.MAX_VALUE, earlyDeparture));
            record.setWorkHours(hours);
            List<String> notes = new ArrayList<>();
            if (checkOut == null) notes.add("Missing checkout punch");
            if (hours != null && minHours != null && hours.compareTo(minHours) < 0) notes.add("Below minimum work hours");
            if (!notes.isEmpty()) record.setRemarks(SchedulerSupport.truncate(String.join("; ", notes), 450));
            attendanceRepo.save(record);
            processed++;
        }
        return processed;
    }

    @Transactional(readOnly = true)
    public int lateArrivalDigest() {
        LocalDate date = LocalDate.now().minusDays(1);
        Map<Long, Employee> employees = support.employeeMap();
        Map<Long, List<AttendanceRecord>> byManager = new HashMap<>();
        List<AttendanceRecord> unassigned = new ArrayList<>();
        for (AttendanceRecord rec : attendanceRepo.findByAttendanceDate(date)) {
            if (rec.getLateMinutes() <= 0 && rec.getEarlyDepartureMinutes() <= 0) continue;
            Employee emp = employees.get(rec.getEmployeeId());
            Long managerId = emp == null ? null : emp.getReportingManagerId();
            if (managerId == null) {
                unassigned.add(rec);
            } else {
                byManager.computeIfAbsent(managerId, id -> new ArrayList<>()).add(rec);
            }
        }
        int sent = 0;
        for (Map.Entry<Long, List<AttendanceRecord>> entry : byManager.entrySet()) {
            List<AttendanceRecord> records = entry.getValue();
            String detail = records.stream()
                    .map(r -> {
                        Employee emp = employees.get(r.getEmployeeId());
                        String name = emp == null ? "Employee #" + r.getEmployeeId() : emp.getFullName();
                        return name + " (late " + r.getLateMinutes() + "m, early " + r.getEarlyDepartureMinutes() + "m)";
                    })
                    .collect(Collectors.joining("; "));
            support.notifyEmployee(entry.getKey(), "ATTENDANCE", "Late arrival digest for " + date,
                    SchedulerSupport.truncate(records.size() + " attendance exception(s): " + detail, 900),
                    "/attendance");
            sent++;
        }
        if (!unassigned.isEmpty()) {
            String detail = unassigned.stream()
                    .map(r -> "Employee #" + r.getEmployeeId() + " (late " + r.getLateMinutes()
                            + "m, early " + r.getEarlyDepartureMinutes() + "m)")
                    .collect(Collectors.joining("; "));
            support.notifyRoles(Set.of("ROLE_HR_ADMIN", "ROLE_HR_EXECUTIVE"), "ATTENDANCE",
                    "Unassigned attendance exception digest for " + date,
                    SchedulerSupport.truncate(unassigned.size() + " exception(s): " + detail, 900),
                    "/attendance");
            sent++;
        }
        return sent;
    }

    private static Set<String> weeklyOffDays(AttendancePolicy policy) {
        String raw = policy == null ? null : policy.getWeeklyOffDays();
        if (raw == null || raw.isBlank()) return Set.of(DayOfWeek.SATURDAY.name(), DayOfWeek.SUNDAY.name());
        return Arrays.stream(raw.split(","))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private static LocalTime parseTime(String value, LocalTime fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return LocalTime.parse(value.trim(), TIME_FMT);
        } catch (Exception ex) {
            return fallback;
        }
    }
}
