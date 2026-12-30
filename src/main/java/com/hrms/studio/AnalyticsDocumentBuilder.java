package com.hrms.studio;

import com.hrms.audit.AuditLog;
import com.hrms.employee.Employee;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveType;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.util.DateTimeUtil;
import com.hrms.util.StringFormatUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AnalyticsDocumentBuilder implements DocumentBuilder {

    private static final Set<DocumentType> TYPES = Set.of(
            DocumentType.HEADCOUNT_REPORT, DocumentType.ATTRITION_REPORT, DocumentType.LEAVE_BALANCE_REPORT,
            DocumentType.REIMBURSEMENT_REPORT, DocumentType.AUDIT_COMPLIANCE_REPORT);

    private final StudioDataResolver data;

    public AnalyticsDocumentBuilder(StudioDataResolver data) {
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
        DocumentSpec.Builder b = base(type, employeeId, ov, referenceNo, verificationToken, data)
                .showSignature(false).recipientName("").recipientLines("").landscape(true);
        return switch (type) {
            case HEADCOUNT_REPORT -> headcount(b);
            case ATTRITION_REPORT -> attrition(b);
            case LEAVE_BALANCE_REPORT -> leaveBalanceReport(b, ov);
            case REIMBURSEMENT_REPORT -> reimbursementReport(b);
            case AUDIT_COMPLIANCE_REPORT -> auditCompliance(b);
            default -> b.build();
        };
    }

    private DocumentSpec headcount(DocumentSpec.Builder b) {
        List<Employee> employees = data.allEmployees();
        Map<String, Long> byDept = employees.stream().collect(Collectors.groupingBy(
                e -> data.deptName(e.getDepartmentId()), LinkedHashMap::new, Collectors.counting()));
        Map<String, Long> byLocation = employees.stream().collect(Collectors.groupingBy(
                e -> data.locName(e.getLocationId()), LinkedHashMap::new, Collectors.counting()));
        Map<String, Long> byStatus = employees.stream().collect(Collectors.groupingBy(
                e -> StudioDataResolver.orDash(e.getEmploymentStatus()), LinkedHashMap::new, Collectors.counting()));

        List<List<String>> rows = new ArrayList<>();
        int max = Math.max(Math.max(byDept.size(), byLocation.size()), byStatus.size());
        List<String> depts = new ArrayList<>(byDept.keySet());
        List<String> locs = new ArrayList<>(byLocation.keySet());
        List<String> statuses = new ArrayList<>(byStatus.keySet());
        for (int i = 0; i < max; i++) {
            rows.add(List.of(
                    i < depts.size() ? depts.get(i) : "—",
                    i < depts.size() ? String.valueOf(byDept.get(depts.get(i))) : "—",
                    i < locs.size() ? locs.get(i) : "—",
                    i < locs.size() ? String.valueOf(byLocation.get(locs.get(i))) : "—",
                    i < statuses.size() ? statuses.get(i) : "—",
                    i < statuses.size() ? String.valueOf(byStatus.get(statuses.get(i))) : "—"));
        }
        b.title("Headcount Report").subtitle("Workforce Distribution as on " + today()).watermark("ORIGINAL");
        b.callout("Total Employees on Record: " + employees.size()
                + "  |  Active: " + byStatus.getOrDefault("ACTIVE", 0L));
        b.table(DocumentTable.wide(List.of("Department", "Headcount", "Location", "Headcount", "Status", "Headcount"), rows)
                .withTotals(List.of("TOTAL", String.valueOf(employees.size()), "TOTAL", String.valueOf(employees.size()),
                        "TOTAL", String.valueOf(employees.size()))));
        return b.build();
    }

    private DocumentSpec attrition(DocumentSpec.Builder b) {
        List<ExitRequest> exits = data.exitRequests();
        Map<String, Long> byMonth = exits.stream()
                .filter(e -> e.getResignationDate() != null)
                .collect(Collectors.groupingBy(e -> YearMonth.from(e.getResignationDate()).toString(),
                        LinkedHashMap::new, Collectors.counting()));
        Map<String, Long> byReason = exits.stream()
                .collect(Collectors.groupingBy(e -> StringFormatUtil.safeTruncate(
                        StudioDataResolver.orDash(e.getReason()), 60), LinkedHashMap::new, Collectors.counting()));
        long active = data.allEmployees().stream()
                .filter(e -> "ACTIVE".equalsIgnoreCase(e.getEmploymentStatus())).count();
        double rate = active + exits.size() == 0 ? 0.0 : 100.0 * exits.size() / (active + exits.size());

        List<List<String>> rows = new ArrayList<>();
        List<String> months = new ArrayList<>(byMonth.keySet());
        List<String> reasons = new ArrayList<>(byReason.keySet());
        for (int i = 0; i < Math.max(months.size(), reasons.size()); i++) {
            rows.add(List.of(
                    i < months.size() ? months.get(i) : "—",
                    i < months.size() ? String.valueOf(byMonth.get(months.get(i))) : "—",
                    i < reasons.size() ? reasons.get(i) : "—",
                    i < reasons.size() ? String.valueOf(byReason.get(reasons.get(i))) : "—"));
        }
        b.title("Attrition Report").subtitle("Separation Trend Analysis · " + today()).watermark("CONFIDENTIAL");
        b.callout(String.format("Total Separations: %d  |  Active Headcount: %d  |  Attrition Rate: %.2f%%",
                exits.size(), active, rate));
        b.table(DocumentTable.wide(List.of("Month", "Exits", "Reason (Truncated)", "Count"), rows)
                .withTotals(List.of("TOTAL", String.valueOf(exits.size()), "TOTAL", String.valueOf(exits.size()))));
        return b.build();
    }

    private DocumentSpec leaveBalanceReport(DocumentSpec.Builder b, Map<String, String> ov) {
        int year = Integer.parseInt(ov.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
        Map<Long, LeaveType> types = data.leaveTypesById();
        Map<Long, List<LeaveBalance>> byEmployee = data.leaveBalancesByYear(year).stream()
                .collect(Collectors.groupingBy(LeaveBalance::getEmployeeId, LinkedHashMap::new, Collectors.toList()));
        BigDecimal grandEntitled = BigDecimal.ZERO;
        BigDecimal grandUsed = BigDecimal.ZERO;
        BigDecimal grandBalance = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (Map.Entry<Long, List<LeaveBalance>> entry : byEmployee.entrySet()) {
            Employee emp = data.employee(entry.getKey()).orElse(null);
            BigDecimal entitled = BigDecimal.ZERO;
            BigDecimal used = BigDecimal.ZERO;
            String typeBreakdown = entry.getValue().stream()
                    .map(lb -> (types.containsKey(lb.getLeaveTypeId())
                            ? types.get(lb.getLeaveTypeId()).getCode() : "#" + lb.getLeaveTypeId())
                            + ": " + closing(lb).toPlainString())
                    .collect(Collectors.joining(", "));
            for (LeaveBalance lb : entry.getValue()) {
                entitled = entitled.add(nz(lb.getEntitlement())).add(nz(lb.getAccrued())).add(nz(lb.getCarriedForward()));
                used = used.add(nz(lb.getUsed()));
            }
            BigDecimal balance = entitled.add(nz(entry.getValue().get(0).getAdjusted())).subtract(used)
                    .subtract(nz(entry.getValue().get(0).getPending())).max(BigDecimal.ZERO);
            grandEntitled = grandEntitled.add(entitled);
            grandUsed = grandUsed.add(used);
            grandBalance = grandBalance.add(balance);
            rows.add(List.of(emp == null ? "#" + entry.getKey() : StudioDataResolver.orDash(emp.getEmployeeCode()),
                    emp == null ? "Employee #" + entry.getKey() : StudioDataResolver.orDash(emp.getFullName()),
                    emp == null ? "—" : data.deptName(emp.getDepartmentId()),
                    entitled.toPlainString(), used.toPlainString(), balance.toPlainString(),
                    StringFormatUtil.safeTruncate(typeBreakdown, 90)));
        }
        b.title("Leave Balance Report").subtitle("Calendar Year " + year + " · " + today());
        b.table(DocumentTable.wide(List.of("Code", "Employee", "Department", "Entitled", "Used", "Balance", "Type-wise Balance"), rows)
                .withTotals(List.of("TOTAL", byEmployee.size() + " employees", "—",
                        grandEntitled.toPlainString(), grandUsed.toPlainString(), grandBalance.toPlainString(), "—")));
        return b.build();
    }

    private DocumentSpec reimbursementReport(DocumentSpec.Builder b) {
        List<ExpenseClaim> claims = data.expenseClaims();
        BigDecimal total = BigDecimal.ZERO;
        Map<String, BigDecimal> byStatus = new LinkedHashMap<>();
        List<List<String>> rows = new ArrayList<>();
        for (ExpenseClaim c : claims) {
            BigDecimal amount = c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount();
            total = total.add(amount);
            byStatus.merge(StudioDataResolver.orDash(c.getStatus()), amount, BigDecimal::add);
            Employee emp = data.employee(c.getEmployeeId()).orElse(null);
            rows.add(List.of(StudioDataResolver.orDash(c.getClaimNumber()),
                    emp == null ? "#" + c.getEmployeeId() : StudioDataResolver.orDash(emp.getFullName()),
                    StudioDataResolver.orDash(c.getTitle()),
                    DateTimeUtil.formatDate(c.getClaimDate()),
                    StudioDataResolver.orDash(c.getStatus()),
                    StudioDataResolver.money(amount)));
        }
        b.title("Reimbursement Report").subtitle("Expense Claims & Disbursements · " + today()).watermark("CONFIDENTIAL");
        b.callout("Total Claims: " + claims.size() + "  |  Total Amount: " + StudioDataResolver.money(total)
                + "  |  By Status: " + byStatus.entrySet().stream()
                .map(e -> e.getKey() + " " + StudioDataResolver.money(e.getValue()))
                .collect(Collectors.joining("; ")));
        b.table(DocumentTable.wide(List.of("Claim No.", "Employee", "Title", "Claim Date", "Status", "Amount (INR)"), rows)
                .withTotals(List.of("TOTAL", claims.size() + " claims", "—", "—", "—", StudioDataResolver.money(total))));
        return b.build();
    }

    private DocumentSpec auditCompliance(DocumentSpec.Builder b) {
        List<AuditLog> logs = data.recentAuditLogs(50);
        long denied = logs.stream().filter(l -> l.getAction() != null && l.getAction().contains("DENIED")).count();
        long failed = logs.stream().filter(l -> l.getAction() != null && l.getAction().contains("FAILED")).count();
        List<List<String>> rows = new ArrayList<>();
        for (AuditLog log : logs) {
            rows.add(List.of(DateTimeUtil.formatDateTime(log.getCreatedAt()),
                    StudioDataResolver.orDash(log.getActor()),
                    StudioDataResolver.orDash(log.getAction()),
                    StudioDataResolver.orDash(log.getEntityType()),
                    StringFormatUtil.safeTruncate(StudioDataResolver.orDash(log.getDescription()), 90),
                    StudioDataResolver.orDash(log.getIpAddress())));
        }
        b.title("Audit & Compliance Report").subtitle("Security Event Summary · "
                + DateTimeUtil.formatDateTime(LocalDateTime.now())).watermark("CONFIDENTIAL");
        b.callout("Recent Events: " + logs.size() + "  |  Access Denied: " + denied
                + "  |  Failed Logins: " + failed
                + "  |  Cumulative Sensitive Access Logs: " + data.sensitiveAccessCount());
        b.table(DocumentTable.wide(List.of("Timestamp", "Actor", "Action", "Entity", "Description", "IP"), rows));
        return b.build();
    }

    private BigDecimal closing(LeaveBalance lb) {
        return nz(lb.getEntitlement()).add(nz(lb.getAccrued())).add(nz(lb.getCarriedForward()))
                .add(nz(lb.getAdjusted())).subtract(nz(lb.getUsed())).subtract(nz(lb.getPending())).max(BigDecimal.ZERO);
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
