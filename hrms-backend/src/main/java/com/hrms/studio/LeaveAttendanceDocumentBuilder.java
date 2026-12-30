package com.hrms.studio;

import com.hrms.attendance.AttendanceRecord;
import com.hrms.employee.Employee;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveType;
import com.hrms.organization.Holiday;
import com.hrms.schedule.Shift;
import com.hrms.schedule.ShiftAssignment;
import com.hrms.util.DateTimeUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class LeaveAttendanceDocumentBuilder implements DocumentBuilder {

    private static final Set<DocumentType> TYPES = Set.of(
            DocumentType.ATTENDANCE_STATEMENT, DocumentType.LEAVE_STATEMENT, DocumentType.HOLIDAY_LIST,
            DocumentType.SHIFT_ROSTER_SHEET, DocumentType.LEAVE_APPROVAL_FORM);

    private final StudioDataResolver data;

    public LeaveAttendanceDocumentBuilder(StudioDataResolver data) {
        this.data = data;
    }

    @Override
    public boolean supports(DocumentType type) {
        return TYPES.contains(type);
    }

    @Override
    public DocumentSpec build(DocumentType type, Long employeeId, Map<String, String> overrides,
                              String referenceNo, String verificationToken) {
        Map<String, String> ov = overrides == null ? Map.of() : overrides;
        DocumentSpec.Builder b = base(type, employeeId, ov, referenceNo, verificationToken, data);
        return switch (type) {
            case ATTENDANCE_STATEMENT -> attendanceStatement(b, employeeId, ov);
            case LEAVE_STATEMENT -> leaveStatement(b, employeeId, ov);
            case HOLIDAY_LIST -> holidayList(b, ov);
            case SHIFT_ROSTER_SHEET -> shiftRoster(b, ov);
            case LEAVE_APPROVAL_FORM -> leaveApprovalForm(b, employeeId, ov);
            default -> b.build();
        };
    }

    private DocumentSpec attendanceStatement(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        YearMonth ym = YearMonth.now();
        LocalDate from = parseDate(ov.get("fromDate"), ym.atDay(1));
        LocalDate to = parseDate(ov.get("toDate"), ym.atEndOfMonth());
        List<AttendanceRecord> records = data.attendance(employeeId, from, to);
        long present = records.stream().filter(r -> "PRESENT".equalsIgnoreCase(r.getStatus())).count();
        long absent = records.stream().filter(r -> "ABSENT".equalsIgnoreCase(r.getStatus())).count();
        long late = records.stream().filter(r -> r.getLateMinutes() > 0).count();
        long totalHours = 0;
        List<List<String>> rows = new ArrayList<>();
        for (AttendanceRecord r : records) {
            totalHours += r.getWorkHours() == null ? 0 : r.getWorkHours().longValue();
            rows.add(List.of(DateTimeUtil.formatDate(r.getAttendanceDate()),
                    r.getCheckIn() == null ? "—" : r.getCheckIn().toLocalTime().toString(),
                    r.getCheckOut() == null ? "—" : r.getCheckOut().toLocalTime().toString(),
                    StudioDataResolver.orDash(r.getStatus()),
                    r.getWorkHours() == null ? "—" : r.getWorkHours().toPlainString(),
                    String.valueOf(r.getLateMinutes())));
        }
        b.title("Attendance Statement").subtitle("Period: " + DateTimeUtil.formatDate(from) + " to " + DateTimeUtil.formatDate(to));
        b.keyValues(Map.of(
                "Total Records", String.valueOf(records.size()),
                "Present Days", String.valueOf(present),
                "Absent Days", String.valueOf(absent),
                "Late Arrivals", String.valueOf(late),
                "Total Work Hours", String.valueOf(totalHours)));
        b.section(DocumentSection.withTable("Attendance Log", DocumentTable.of(
                List.of("Date", "Check In", "Check Out", "Status", "Hours", "Late (min)"), rows)));
        return b.build();
    }

    private DocumentSpec leaveStatement(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        int year = Integer.parseInt(ov.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
        Map<Long, LeaveType> types = data.leaveTypesById();
        BigDecimal totalEntitled = BigDecimal.ZERO;
        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal totalBalance = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (LeaveBalance lb : data.leaveBalances(employeeId, year)) {
            LeaveType lt = types.get(lb.getLeaveTypeId());
            BigDecimal entitled = nz(lb.getEntitlement()).add(nz(lb.getAccrued())).add(nz(lb.getCarriedForward()));
            BigDecimal used = nz(lb.getUsed());
            BigDecimal pending = nz(lb.getPending());
            BigDecimal balance = entitled.add(nz(lb.getAdjusted())).subtract(used).subtract(pending).max(BigDecimal.ZERO);
            totalEntitled = totalEntitled.add(entitled);
            totalUsed = totalUsed.add(used);
            totalBalance = totalBalance.add(balance);
            rows.add(List.of(lt == null ? "#" + lb.getLeaveTypeId() : lt.getName(),
                    entitled.toPlainString(), used.toPlainString(), pending.toPlainString(), balance.toPlainString()));
        }
        b.title("Leave Statement").subtitle("Calendar Year " + year + " · " + today());
        b.section(DocumentSection.withTable("Leave Balance Summary", DocumentTable.of(
                List.of("Leave Type", "Entitled Days", "Used Days", "Pending Days", "Closing Balance"), rows)
                .withTotals(List.of("TOTAL", totalEntitled.toPlainString(), totalUsed.toPlainString(),
                        "—", totalBalance.toPlainString()))));
        b.callout("Closing leave balance as on " + today() + ": " + totalBalance.toPlainString() + " days.");
        return b.build();
    }

    private DocumentSpec holidayList(DocumentSpec.Builder b, Map<String, String> ov) {
        int year = Integer.parseInt(ov.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
        List<Holiday> holidays = data.holidays().stream()
                .filter(h -> h.getHolidayDate() != null && h.getHolidayDate().getYear() == year)
                .sorted(Comparator.comparing(Holiday::getHolidayDate))
                .toList();
        List<List<String>> rows = new ArrayList<>();
        for (Holiday h : holidays) {
            rows.add(List.of(DateTimeUtil.formatDate(h.getHolidayDate()),
                    StudioDataResolver.orDash(h.getName()),
                    StudioDataResolver.orDash(h.getHolidayType()),
                    h.getLocationId() == null ? "All Locations" : data.locName(h.getLocationId()),
                    h.isOptional() ? "Optional" : "Mandatory"));
        }
        b.title("Holiday List").subtitle("Calendar Year " + year).showSignature(false)
                .recipientName("").recipientLines("").landscape(true);
        b.table(DocumentTable.wide(List.of("Date", "Holiday Name", "Type", "Location", "Applicability"), rows));
        b.callout("Total notified holidays for " + year + ": " + holidays.size());
        return b.build();
    }

    private DocumentSpec shiftRoster(DocumentSpec.Builder b, Map<String, String> ov) {
        List<List<String>> rows = new ArrayList<>();
        for (ShiftAssignment assignment : data.shiftAssignments()) {
            Employee emp = data.employee(assignment.getEmployeeId()).orElse(null);
            Shift shift = data.shift(assignment.getShiftId());
            rows.add(List.of(emp == null ? "#" + assignment.getEmployeeId() : StudioDataResolver.orDash(emp.getEmployeeCode()),
                    emp == null ? "Employee #" + assignment.getEmployeeId() : StudioDataResolver.orDash(emp.getFullName()),
                    shift == null ? "#" + assignment.getShiftId() : StudioDataResolver.orDash(shift.getName()),
                    shift == null ? "—" : StudioDataResolver.orDash(shift.getStartTime() + " - " + shift.getEndTime()),
                    DateTimeUtil.formatDate(assignment.getEffectiveDate()),
                    StudioDataResolver.orDash(assignment.getStatus())));
        }
        b.title("Shift Roster Sheet").subtitle("Workforce Shift Allocation · " + today())
                .showSignature(false).recipientName("").recipientLines("").landscape(true);
        b.table(DocumentTable.wide(List.of("Code", "Employee", "Shift", "Timing", "Effective From", "Status"), rows));
        b.callout("Total shift assignments on record: " + rows.size());
        return b.build();
    }

    private DocumentSpec leaveApprovalForm(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        b.title("Leave Approval Form").subtitle("Leave Request & Authorization · " + today());
        b.keyValues(Map.of(
                "Employee", data.employeeVars(data.employee(employeeId).orElse(null)).get("employeeName"),
                "Employee Code", data.employeeVars(data.employee(employeeId).orElse(null)).get("employeeCode"),
                "Leave Type", ov.getOrDefault("leaveType", "Casual Leave"),
                "From Date", ov.getOrDefault("fromDate", "—"),
                "To Date", ov.getOrDefault("toDate", "—"),
                "Total Days", ov.getOrDefault("totalDays", "—"),
                "Reason", ov.getOrDefault("reason", "As stated by the employee"),
                "Leave Balance", ov.getOrDefault("leaveBalance", "To be verified"),
                "Request Status", ov.getOrDefault("status", "PENDING")));
        b.signatureLabels("Reporting Manager Approval\nSignature, Name & Date",
                "HR Approval / Employee Acknowledgement\nSignature, Name & Date");
        return b.build();
    }

    private LocalDate parseDate(String value, LocalDate fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return LocalDate.parse(value);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
