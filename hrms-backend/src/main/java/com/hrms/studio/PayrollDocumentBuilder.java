package com.hrms.studio;

import com.hrms.employee.Employee;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.leave.LeaveBalance;
import com.hrms.leave.LeaveType;
import com.hrms.payroll.EmployeeSalary;
import com.hrms.payroll.PayrollLine;
import com.hrms.payroll.Payslip;
import com.hrms.util.DateTimeUtil;
import com.hrms.util.NumberToWordsUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class PayrollDocumentBuilder implements DocumentBuilder {

    private static final Set<DocumentType> TYPES = Set.of(
            DocumentType.PAYSLIP, DocumentType.SALARY_CERTIFICATE, DocumentType.INCOME_TAX_SUMMARY,
            DocumentType.PAYROLL_REGISTER, DocumentType.LEAVE_ENCASHMENT_STATEMENT,
            DocumentType.FINAL_SETTLEMENT_STATEMENT, DocumentType.BONUS_LETTER);

    private final StudioDataResolver data;

    public PayrollDocumentBuilder(StudioDataResolver data) {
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
                .watermark("CONFIDENTIAL");
        return switch (type) {
            case PAYSLIP -> payslip(b, employeeId, ov);
            case SALARY_CERTIFICATE -> salaryCertificate(b, employeeId, ov);
            case INCOME_TAX_SUMMARY -> incomeTaxSummary(b, employeeId, ov);
            case PAYROLL_REGISTER -> payrollRegister(b, ov);
            case LEAVE_ENCASHMENT_STATEMENT -> leaveEncashment(b, employeeId, empOrNull(employeeId), ov);
            case FINAL_SETTLEMENT_STATEMENT -> finalSettlement(b, employeeId, ov);
            case BONUS_LETTER -> bonusLetter(b, employeeId, ov);
            default -> b.build();
        };
    }

    private Employee empOrNull(Long employeeId) {
        return data.employee(employeeId).orElse(null);
    }

    private DocumentSpec payslip(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        Payslip slip = data.payslips(employeeId).stream().findFirst().orElse(null);
        EmployeeSalary salary = data.activeSalary(employeeId);
        PayrollLine line = slip == null ? null : data.payrollLine(slip.getPayrollLineId());
        String period = slip == null
                ? ov.getOrDefault("period", DateTimeUtil.formatMonthYear(LocalDate.now().getYear(), LocalDate.now().getMonthValue()))
                : DateTimeUtil.formatMonthYear(slip.getPeriodYear(), slip.getPeriodMonth());
        b.title("Salary Payslip").subtitle("Pay Period: " + period + " · Issued " + today());
        BigDecimal gross = slip == null ? safeDec(salary == null ? null : salary.getGrossSalary()) : nz(slip.getGrossAmount());
        BigDecimal earnings = slip == null ? BigDecimal.ZERO : nz(slip.getEarnings());
        BigDecimal deductions = slip == null ? BigDecimal.ZERO : nz(slip.getDeductions());
        BigDecimal net = slip == null ? gross.subtract(deductions) : nz(slip.getNetAmount());

        Map<String, String> kv = new LinkedHashMap<>();
        kv.put("Pay Period", period);
        kv.put("Employee Code", data.employeeVars(empOrNull(employeeId)).get("employeeCode"));
        kv.put("Department", data.employeeVars(empOrNull(employeeId)).get("department"));
        kv.put("Designation", data.employeeVars(empOrNull(employeeId)).get("designation"));
        kv.put("Working Days", line == null ? "—" : String.valueOf(line.getWorkingDays()));
        kv.put("Paid Days", line == null ? "—" : String.valueOf(line.getPaidDays()));
        kv.put("Loss of Pay", StudioDataResolver.money(line == null ? BigDecimal.ZERO : nz(line.getLossOfPay())));
        kv.put("Bank Account", data.maskBankAccount(empOrNull(employeeId) == null ? null : empOrNull(employeeId).getBankAccountNumber()));
        b.keyValues(kv);

        List<List<String>> rows = List.of(
                List.of("Gross Earnings", StudioDataResolver.money(gross), "Total Deductions", StudioDataResolver.money(deductions)),
                List.of("Additional Earnings", StudioDataResolver.money(earnings), "Loss of Pay / Other", StudioDataResolver.money(line == null ? BigDecimal.ZERO : nz(line.getLossOfPay()))),
                List.of("Net Payable", StudioDataResolver.money(net), "Amount in Words", NumberToWordsUtil.toIndianRupees(net)));
        b.table(DocumentTable.of(List.of("Earnings", "Amount (INR)", "Deductions", "Amount (INR)"), rows));
        b.callout("NET PAYABLE: " + StudioDataResolver.money(net) + "  (" + NumberToWordsUtil.toIndianRupees(net) + ")");
        return b.build();
    }

    private DocumentSpec salaryCertificate(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        EmployeeSalary salary = data.activeSalary(employeeId);
        List<Payslip> slips = data.payslips(employeeId);
        BigDecimal ytdGross = BigDecimal.ZERO;
        BigDecimal ytdNet = BigDecimal.ZERO;
        int currentYear = LocalDate.now().getYear();
        for (Payslip p : slips) {
            if (p.getPeriodYear() == currentYear) {
                ytdGross = ytdGross.add(nz(p.getGrossAmount()));
                ytdNet = ytdNet.add(nz(p.getNetAmount()));
            }
        }
        BigDecimal monthly = salary != null && salary.getGrossSalary() != null ? salary.getGrossSalary() : ytdGross;
        b.title("Salary Certificate").subtitle("Certified Compensation Statement · FY " + currentYear + "-" + String.format("%02d", (currentYear + 1) % 100));
        b.paragraph("This is to certify that " + data.employeeVars(empOrNull(employeeId)).get("employeeName")
                + ", Employee Code " + data.employeeVars(empOrNull(employeeId)).get("employeeCode")
                + ", is employed with " + data.orgName() + " as "
                + data.employeeVars(empOrNull(employeeId)).get("designation") + " and draws a gross monthly salary of "
                + StudioDataResolver.money(monthly) + ".");
        b.keyValues(Map.of(
                "Effective From", salary == null ? "—" : DateTimeUtil.formatDate(salary.getEffectiveFrom()),
                "Monthly Gross", StudioDataResolver.money(monthly),
                "YTD Gross (" + currentYear + ")", StudioDataResolver.money(ytdGross),
                "YTD Net (" + currentYear + ")", StudioDataResolver.money(ytdNet),
                "Currency", "INR"));
        return b.build();
    }

    private DocumentSpec incomeTaxSummary(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        int year = Integer.parseInt(ov.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
        List<Payslip> slips = data.payslips(employeeId).stream()
                .filter(p -> p.getPeriodYear() == year).toList();
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deductions = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (Payslip p : slips) {
            gross = gross.add(nz(p.getGrossAmount()));
            deductions = deductions.add(nz(p.getDeductions()));
            rows.add(List.of(DateTimeUtil.formatMonthYear(p.getPeriodYear(), p.getPeriodMonth()),
                    StudioDataResolver.money(p.getGrossAmount()),
                    StudioDataResolver.money(p.getDeductions()),
                    StudioDataResolver.money(p.getNetAmount())));
        }
        BigDecimal taxDeducted = parseDecimal(ov.get("taxDeducted"), deductions);
        b.title("Income Tax Summary").subtitle("Financial Year " + year + "-" + String.format("%02d", (year + 1) % 100) + " · " + today());
        b.paragraph("Summary of income credited and statutory deductions recorded for "
                + data.employeeVars(empOrNull(employeeId)).get("employeeName")
                + " during FY " + year + "-" + String.format("%02d", (year + 1) % 100) + ".");
        b.keyValues(Map.of(
                "Gross Income", StudioDataResolver.money(gross),
                "Total Deductions", StudioDataResolver.money(deductions),
                "Tax Deducted (TDS)", StudioDataResolver.money(taxDeducted),
                "PAN", data.maskPan(empOrNull(employeeId) == null ? null : empOrNull(employeeId).getPanNumber())));
        b.section(DocumentSection.withTable("Monthly Breakdown", DocumentTable.of(
                List.of("Period", "Gross (INR)", "Deductions (INR)", "Net (INR)"), rows)
                .withTotals(List.of("TOTAL", StudioDataResolver.money(gross), StudioDataResolver.money(deductions),
                        StudioDataResolver.money(gross.subtract(deductions))))));
        return b.build();
    }

    private DocumentSpec payrollRegister(DocumentSpec.Builder b, Map<String, String> ov) {
        List<Payslip> slips = data.payslipsByRun(parseLong(ov.get("runId")));
        if (slips.isEmpty()) slips = data.allPayslips();
        BigDecimal grossTotal = BigDecimal.ZERO;
        BigDecimal deductionTotal = BigDecimal.ZERO;
        BigDecimal netTotal = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (Payslip p : slips) {
            Employee e = data.employee(p.getEmployeeId()).orElse(null);
            grossTotal = grossTotal.add(nz(p.getGrossAmount()));
            deductionTotal = deductionTotal.add(nz(p.getDeductions()));
            netTotal = netTotal.add(nz(p.getNetAmount()));
            rows.add(List.of(e == null ? "#" + p.getEmployeeId() : StudioDataResolver.orDash(e.getEmployeeCode()),
                    e == null ? "Employee #" + p.getEmployeeId() : StudioDataResolver.orDash(e.getFullName()),
                    e == null ? "—" : data.deptName(e.getDepartmentId()),
                    DateTimeUtil.formatMonthYear(p.getPeriodYear(), p.getPeriodMonth()),
                    StudioDataResolver.money(p.getGrossAmount()),
                    StudioDataResolver.money(p.getDeductions()),
                    StudioDataResolver.money(p.getNetAmount())));
        }
        b.title("Payroll Register").subtitle("Consolidated Payroll Sheet · " + today())
                .showSignature(false).landscape(true).recipientName("").recipientLines("");
        b.table(DocumentTable.wide(List.of("Code", "Employee", "Department", "Period", "Gross (INR)", "Deductions (INR)", "Net (INR)"), rows)
                .withTotals(List.of("TOTAL", slips.size() + " employees", "—", "—",
                        StudioDataResolver.money(grossTotal), StudioDataResolver.money(deductionTotal),
                        StudioDataResolver.money(netTotal))));
        b.callout("Grand Net Payable: " + StudioDataResolver.money(netTotal) + " (" + NumberToWordsUtil.toIndianRupees(netTotal) + ")");
        return b.build();
    }

    private DocumentSpec leaveEncashment(DocumentSpec.Builder b, Long employeeId, Employee emp, Map<String, String> ov) {
        int year = Integer.parseInt(ov.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
        EmployeeSalary salary = data.activeSalary(employeeId);
        BigDecimal dailyRate = salary != null && salary.getGrossSalary() != null
                ? salary.getGrossSalary().divide(BigDecimal.valueOf(30), 2, RoundingMode.HALF_UP)
                : parseDecimal(ov.get("dailyRate"), BigDecimal.ZERO);
        BigDecimal totalDays = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        Map<Long, LeaveType> types = data.leaveTypesById();
        for (LeaveBalance lb : data.leaveBalances(employeeId, year)) {
            LeaveType lt = types.get(lb.getLeaveTypeId());
            if (lt != null && !lt.isEncashable()) continue;
            BigDecimal available = nz(lb.getEntitlement()).add(nz(lb.getAccrued()))
                    .add(nz(lb.getCarriedForward())).add(nz(lb.getAdjusted()))
                    .subtract(nz(lb.getUsed())).subtract(nz(lb.getPending())).max(BigDecimal.ZERO);
            if (available.signum() <= 0) continue;
            BigDecimal amount = available.multiply(dailyRate).setScale(2, RoundingMode.HALF_UP);
            totalDays = totalDays.add(available);
            rows.add(List.of(lt == null ? "#" + lb.getLeaveTypeId() : lt.getName(),
                    available.toPlainString(), StudioDataResolver.money(dailyRate), StudioDataResolver.money(amount)));
        }
        BigDecimal totalAmount = totalDays.multiply(dailyRate).setScale(2, RoundingMode.HALF_UP);
        b.title("Leave Encashment Statement").subtitle("FY " + year + " · " + today());
        b.keyValues(Map.of(
                "Employee", emp == null ? "—" : StudioDataResolver.orDash(emp.getFullName()),
                "Daily Rate", StudioDataResolver.money(dailyRate),
                "Encashable Days", totalDays.toPlainString(),
                "Gross Encashment", StudioDataResolver.money(totalAmount)));
        b.section(DocumentSection.withTable("Leave Breakdown", DocumentTable.of(
                List.of("Leave Type", "Available Days", "Daily Rate (INR)", "Amount (INR)"), rows)
                .withTotals(List.of("TOTAL", totalDays.toPlainString(),
                        StudioDataResolver.money(dailyRate), StudioDataResolver.money(totalAmount)))));
        b.callout("Encashment Payable: " + NumberToWordsUtil.toIndianRupees(totalAmount));
        return b.build();
    }

    private DocumentSpec finalSettlement(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        ExitRequest exit = data.latestExitRequest(employeeId);
        BigDecimal pendingSalary = parseDecimal(ov.get("pendingSalary"), BigDecimal.ZERO);
        BigDecimal leaveEncashment = parseDecimal(ov.get("leaveEncashment"), BigDecimal.ZERO);
        BigDecimal bonus = parseDecimal(ov.get("bonus"), BigDecimal.ZERO);
        BigDecimal deductions = parseDecimal(ov.get("deductions"), BigDecimal.ZERO);
        BigDecimal net = pendingSalary.add(leaveEncashment).add(bonus).subtract(deductions);
        b.title("Final Settlement Statement").subtitle("Full & Final Settlement · " + today());
        b.keyValues(Map.of(
                "Resignation Date", exit == null ? "—" : DateTimeUtil.formatDate(exit.getResignationDate()),
                "Last Working Day", exit == null ? ov.getOrDefault("lastWorkingDate", "—") : DateTimeUtil.formatDate(exit.getLastWorkingDate()),
                "Settlement Date", ov.getOrDefault("settlementDate", today()),
                "Net Payable", StudioDataResolver.money(net)));
        List<List<String>> rows = List.of(
                List.of("Pending Salary / Notice Pay", StudioDataResolver.money(pendingSalary)),
                List.of("Leave Encashment", StudioDataResolver.money(leaveEncashment)),
                List.of("Bonus / Other Credits", StudioDataResolver.money(bonus)),
                List.of("Less: Deductions & Recoveries", StudioDataResolver.money(deductions.negate())));
        b.section(DocumentSection.withTable("Settlement Components", DocumentTable.of(
                List.of("Component", "Amount (INR)"), rows)
                .withTotals(List.of("NET PAYABLE", StudioDataResolver.money(net)))));
        b.callout("Settlement in words: " + NumberToWordsUtil.toIndianRupees(net)
                + ". Payment will be credited to the employee's registered bank account after clearance sign-off.");
        return b.build();
    }

    private DocumentSpec bonusLetter(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        BigDecimal amount = parseDecimal(ov.get("bonusAmount"), BigDecimal.ZERO);
        b.title("Bonus Intimation Letter").subtitle("Reward & Recognition · " + today());
        b.paragraph("We are pleased to inform you that you have been awarded a "
                + ov.getOrDefault("bonusType", "performance") + " bonus of " + StudioDataResolver.money(amount)
                + " (" + NumberToWordsUtil.toIndianRupees(amount) + "). The amount will be credited with "
                + "the payroll cycle of " + ov.getOrDefault("payrollMonth", "the next applicable month")
                + ", subject to statutory deductions.");
        b.keyValues(Map.of(
                "Bonus Type", ov.getOrDefault("bonusType", "Performance Bonus"),
                "Amount", StudioDataResolver.money(amount),
                "In Words", NumberToWordsUtil.toIndianRupees(amount),
                "Payment Month", ov.getOrDefault("payrollMonth", "Next payroll cycle")));
        b.metadata("employeeId", employeeId == null ? "" : employeeId.toString());
        return b.build();
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal safeDec(BigDecimal value) {
        return nz(value);
    }

    private BigDecimal parseDecimal(String value, BigDecimal fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return new BigDecimal(value.replaceAll("[^0-9.\\-]", ""));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
