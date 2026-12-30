package com.hrms.pdf;

import com.hrms.audit.AuditLog;
import com.hrms.audit.AuditLogRepository;
import com.hrms.audit.SensitiveAccessLogRepository;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.document.LetterRequest;
import com.hrms.document.LetterRequestRepository;
import com.hrms.document.LetterTemplate;
import com.hrms.document.LetterTemplateRepository;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.organization.*;
import com.hrms.payroll.*;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.training.CourseAssignmentRepository;
import com.hrms.training.CourseRepository;
import com.hrms.util.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates styled, print-ready corporate PDFs and bulk ZIP archives for HRMS documents.
 */
@Service
public class PdfGenerationService {

    private final OrganizationProfileRepository orgRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final DesignationRepository designationRepo;
    private final LocationRepository locationRepo;
    private final PayslipRepository payslipRepo;
    private final PayrollRunRepository payrollRunRepo;
    private final PayrollLineRepository payrollLineRepo;
    private final LetterRequestRepository letterRequestRepo;
    private final LetterTemplateRepository letterTemplateRepo;
    private final AuditLogRepository auditLogRepo;
    private final SensitiveAccessLogRepository sensitiveAccessLogRepo;
    private final CourseAssignmentRepository courseAssignmentRepo;
    private final CourseRepository courseRepo;
    private final DataScopeHelper dataScopeHelper;

    public PdfGenerationService(OrganizationProfileRepository orgRepo,
                                EmployeeRepository employeeRepo,
                                DepartmentRepository departmentRepo,
                                DesignationRepository designationRepo,
                                LocationRepository locationRepo,
                                PayslipRepository payslipRepo,
                                PayrollRunRepository payrollRunRepo,
                                PayrollLineRepository payrollLineRepo,
                                LetterRequestRepository letterRequestRepo,
                                LetterTemplateRepository letterTemplateRepo,
                                AuditLogRepository auditLogRepo,
                                SensitiveAccessLogRepository sensitiveAccessLogRepo,
                                CourseAssignmentRepository courseAssignmentRepo,
                                CourseRepository courseRepo,
                                DataScopeHelper dataScopeHelper) {
        this.orgRepo = orgRepo;
        this.employeeRepo = employeeRepo;
        this.departmentRepo = departmentRepo;
        this.designationRepo = designationRepo;
        this.locationRepo = locationRepo;
        this.payslipRepo = payslipRepo;
        this.payrollRunRepo = payrollRunRepo;
        this.payrollLineRepo = payrollLineRepo;
        this.letterRequestRepo = letterRequestRepo;
        this.letterTemplateRepo = letterTemplateRepo;
        this.auditLogRepo = auditLogRepo;
        this.sensitiveAccessLogRepo = sensitiveAccessLogRepo;
        this.courseAssignmentRepo = courseAssignmentRepo;
        this.courseRepo = courseRepo;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional(readOnly = true)
    public byte[] generatePayslipPdf(Long payslipId) {
        Payslip payslip = payslipRepo.findById(payslipId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip", payslipId));
        dataScopeHelper.verifyEmployeeAccess("PAYROLL.VIEW.OWN", payslip.getEmployeeId());
        Employee emp = employeeRepo.findById(payslip.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", payslip.getEmployeeId()));
        PayrollLine line = payrollLineRepo.findById(payslip.getPayrollLineId()).orElse(null);
        return renderPayslip(payslip, emp, line);
    }

    public byte[] renderPayslip(Payslip payslip, Employee emp, PayrollLine line) {
        String period = DateTimeUtil.formatMonthYear(payslip.getPeriodYear(), payslip.getPeriodMonth());
        return writePdf(PageSize.A4, "Payslip - " + period, (doc) -> {
            doc.add(PdfTheme.banner(orgName(), "Salary Payslip", "Pay Period: " + period + "  |  Issued: " + DateTimeUtil.formatDate(LocalDate.now())));

            doc.add(PdfTheme.sectionHeading("Employee Information"));
            PdfPTable info = new PdfPTable(new float[]{1.4f, 2.2f, 1.4f, 2.2f});
            info.setWidthPercentage(100);
            info.setSpacingAfter(12);
            info.addCell(PdfTheme.kvLabelCell("Employee Name"));
            info.addCell(PdfTheme.kvValueCell(emp.getFullName()));
            info.addCell(PdfTheme.kvLabelCell("Employee Code"));
            info.addCell(PdfTheme.kvValueCell(emp.getEmployeeCode()));
            info.addCell(PdfTheme.kvLabelCell("Department"));
            info.addCell(PdfTheme.kvValueCell(deptName(emp.getDepartmentId())));
            info.addCell(PdfTheme.kvLabelCell("Designation"));
            info.addCell(PdfTheme.kvValueCell(desigName(emp.getDesignationId())));
            info.addCell(PdfTheme.kvLabelCell("Location"));
            info.addCell(PdfTheme.kvValueCell(locName(emp.getLocationId())));
            info.addCell(PdfTheme.kvLabelCell("Date of Joining"));
            info.addCell(PdfTheme.kvValueCell(DateTimeUtil.formatDate(emp.getJoiningDate())));
            info.addCell(PdfTheme.kvLabelCell("Bank Account"));
            info.addCell(PdfTheme.kvValueCell(MaskingUtil.maskBankAccount(emp.getBankAccountNumber())));
            info.addCell(PdfTheme.kvLabelCell("PAN"));
            info.addCell(PdfTheme.kvValueCell(MaskingUtil.maskPan(emp.getPanNumber())));
            if (line != null) {
                info.addCell(PdfTheme.kvLabelCell("Working Days"));
                info.addCell(PdfTheme.kvValueCell(String.valueOf(line.getWorkingDays())));
                info.addCell(PdfTheme.kvLabelCell("Paid Days"));
                info.addCell(PdfTheme.kvValueCell(String.valueOf(line.getPaidDays())));
            }
            doc.add(info);

            doc.add(PdfTheme.sectionHeading("Salary Summary"));
            PdfPTable pay = new PdfPTable(new float[]{3f, 1.5f, 3f, 1.5f});
            pay.setWidthPercentage(100);
            pay.setSpacingAfter(12);
            pay.addCell(PdfTheme.headerCell("Earnings", Element.ALIGN_LEFT));
            pay.addCell(PdfTheme.headerCell("Amount (INR)", Element.ALIGN_RIGHT));
            pay.addCell(PdfTheme.headerCell("Deductions", Element.ALIGN_LEFT));
            pay.addCell(PdfTheme.headerCell("Amount (INR)", Element.ALIGN_RIGHT));

            pay.addCell(PdfTheme.dataCell("Gross Earnings", Element.ALIGN_LEFT, false, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell(fmtMoney(payslip.getGrossAmount()), Element.ALIGN_RIGHT, false, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell("Total Deductions", Element.ALIGN_LEFT, false, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell(fmtMoney(payslip.getDeductions()), Element.ALIGN_RIGHT, false, PdfTheme.BODY));

            BigDecimal lop = line != null && line.getLossOfPay() != null ? line.getLossOfPay() : BigDecimal.ZERO;
            pay.addCell(PdfTheme.dataCell("Additional Earnings", Element.ALIGN_LEFT, true, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell(fmtMoney(payslip.getEarnings()), Element.ALIGN_RIGHT, true, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell("Loss of Pay (LOP)", Element.ALIGN_LEFT, true, PdfTheme.BODY));
            pay.addCell(PdfTheme.dataCell(fmtMoney(lop), Element.ALIGN_RIGHT, true, PdfTheme.BODY));
            doc.add(pay);

            PdfPTable net = new PdfPTable(1);
            net.setWidthPercentage(100);
            net.setSpacingAfter(14);
            PdfPCell netCell = new PdfPCell();
            netCell.setBackgroundColor(PdfTheme.EMERALD_BG);
            netCell.setBorderColor(PdfTheme.EMERALD_TEXT);
            netCell.setBorderWidth(1f);
            netCell.setPadding(12);
            netCell.addElement(new Paragraph("NET PAYABLE: INR " + fmtMoney(payslip.getNetAmount()), PdfTheme.BIG_AMOUNT));
            Paragraph words = new Paragraph("In words: " + NumberToWordsUtil.toIndianRupees(payslip.getNetAmount()), PdfTheme.BODY);
            words.setSpacingBefore(4);
            netCell.addElement(words);
            net.addCell(netCell);
            doc.add(net);

            Paragraph note = new Paragraph("This is a system-generated payslip and does not require a physical signature. "
                    + "For payroll discrepancies, contact HR/Payroll within 7 working days.", PdfTheme.SMALL);
            note.setSpacingBefore(12);
            doc.add(note);
        });
    }

    @Transactional(readOnly = true)
    public byte[] generateEmployeeProfilePdf(Long employeeId) {
        Employee emp = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        dataScopeHelper.verifyEmployeeAccess("EMPLOYEE.VIEW.OWN", employeeId);
        UserPrincipal principal = UserDetailsServiceImpl.current();
        boolean showSensitive = principal.hasPermission("EMPLOYEE.VIEW.SENSITIVE");

        return writePdf(PageSize.A4, "Employee Profile - " + emp.getEmployeeCode(), (doc) -> {
            doc.add(PdfTheme.banner(orgName(), emp.getFullName(),
                    emp.getEmployeeCode() + "  |  " + StringFormatUtil.titleCase(emp.getEmploymentStatus())
                            + "  |  Tenure: " + DateTimeUtil.formatTenure(emp.getJoiningDate(), LocalDate.now())));

            doc.add(PdfTheme.sectionHeading("Employment Details"));
            PdfPTable t = new PdfPTable(new float[]{1.5f, 2.5f, 1.5f, 2.5f});
            t.setWidthPercentage(100);
            t.addCell(PdfTheme.kvLabelCell("Employee Code")); t.addCell(PdfTheme.kvValueCell(emp.getEmployeeCode()));
            t.addCell(PdfTheme.kvLabelCell("Work Email")); t.addCell(PdfTheme.kvValueCell(emp.getWorkEmail()));
            t.addCell(PdfTheme.kvLabelCell("Department")); t.addCell(PdfTheme.kvValueCell(deptName(emp.getDepartmentId())));
            t.addCell(PdfTheme.kvLabelCell("Designation")); t.addCell(PdfTheme.kvValueCell(desigName(emp.getDesignationId())));
            t.addCell(PdfTheme.kvLabelCell("Location")); t.addCell(PdfTheme.kvValueCell(locName(emp.getLocationId())));
            t.addCell(PdfTheme.kvLabelCell("Employment Type")); t.addCell(PdfTheme.kvValueCell(emp.getEmploymentType()));
            t.addCell(PdfTheme.kvLabelCell("Joining Date")); t.addCell(PdfTheme.kvValueCell(DateTimeUtil.formatDate(emp.getJoiningDate())));
            t.addCell(PdfTheme.kvLabelCell("Confirmation Date")); t.addCell(PdfTheme.kvValueCell(DateTimeUtil.formatDate(emp.getConfirmationDate())));
            doc.add(t);

            doc.add(PdfTheme.sectionHeading("Personal Details"));
            PdfPTable p = new PdfPTable(new float[]{1.5f, 2.5f, 1.5f, 2.5f});
            p.setWidthPercentage(100);
            p.addCell(PdfTheme.kvLabelCell("Mobile")); p.addCell(PdfTheme.kvValueCell(emp.getMobile()));
            p.addCell(PdfTheme.kvLabelCell("Personal Email")); p.addCell(PdfTheme.kvValueCell(emp.getPersonalEmail()));
            p.addCell(PdfTheme.kvLabelCell("Date of Birth")); p.addCell(PdfTheme.kvValueCell(DateTimeUtil.formatDate(emp.getDateOfBirth())));
            p.addCell(PdfTheme.kvLabelCell("Gender")); p.addCell(PdfTheme.kvValueCell(emp.getGender()));
            p.addCell(PdfTheme.kvLabelCell("Blood Group")); p.addCell(PdfTheme.kvValueCell(emp.getBloodGroup()));
            p.addCell(PdfTheme.kvLabelCell("Marital Status")); p.addCell(PdfTheme.kvValueCell(emp.getMaritalStatus()));
            doc.add(p);

            doc.add(PdfTheme.sectionHeading("Statutory & Banking Identifiers"));
            PdfPTable s = new PdfPTable(new float[]{1.5f, 2.5f, 1.5f, 2.5f});
            s.setWidthPercentage(100);
            s.addCell(PdfTheme.kvLabelCell("PAN"));
            s.addCell(PdfTheme.kvValueCell(showSensitive ? emp.getPanNumber() : MaskingUtil.maskPan(emp.getPanNumber())));
            s.addCell(PdfTheme.kvLabelCell("Aadhaar"));
            s.addCell(PdfTheme.kvValueCell(showSensitive ? emp.getAadhaarNumber() : MaskingUtil.maskAadhaar(emp.getAadhaarNumber())));
            s.addCell(PdfTheme.kvLabelCell("Bank Name"));
            s.addCell(PdfTheme.kvValueCell(emp.getBankName()));
            s.addCell(PdfTheme.kvLabelCell("Account No."));
            s.addCell(PdfTheme.kvValueCell(showSensitive ? emp.getBankAccountNumber() : MaskingUtil.maskBankAccount(emp.getBankAccountNumber())));
            doc.add(s);
        });
    }

    public byte[] renderLetterPdf(String title, Employee emp, String bodyText, String referenceNo) {
        return writePdf(PageSize.A4, title, (doc) -> {
            doc.add(PdfTheme.banner(orgName(), title,
                    "Ref: " + referenceNo + "  |  Date: " + DateTimeUtil.formatDate(LocalDate.now())));

            Paragraph recipient = new Paragraph();
            recipient.setSpacingBefore(12);
            recipient.setSpacingAfter(14);
            recipient.add(new Chunk("To,\n", PdfTheme.SMALL));
            recipient.add(new Chunk(emp.getFullName() + "\n", PdfTheme.BODY_BOLD));
            recipient.add(new Chunk("Employee Code: " + emp.getEmployeeCode() + "\n", PdfTheme.BODY));
            recipient.add(new Chunk("Department: " + deptName(emp.getDepartmentId()) + "\n", PdfTheme.BODY));
            doc.add(recipient);

            for (String para : (bodyText == null ? "" : bodyText).split("\\r?\\n\\r?\\n")) {
                Paragraph p = new Paragraph(para.trim(), PdfTheme.BODY);
                p.setLeading(16f);
                p.setSpacingAfter(10);
                p.setAlignment(Element.ALIGN_JUSTIFIED);
                doc.add(p);
            }

            Paragraph sign = new Paragraph();
            sign.setSpacingBefore(32);
            sign.add(new Chunk("Sincerely,\n\n", PdfTheme.BODY));
            sign.add(new Chunk("Human Resources Department\n", PdfTheme.BODY_BOLD));
            sign.add(new Chunk(orgName(), PdfTheme.SMALL));
            doc.add(sign);
        });
    }

    @Transactional(readOnly = true)
    public byte[] generateLetterPdf(Long letterRequestId) {
        LetterRequest req = letterRequestRepo.findById(letterRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("LetterRequest", letterRequestId));
        dataScopeHelper.verifyEmployeeAccess("DOCUMENT.LETTER.REQUEST", req.getEmployeeId());
        Employee emp = employeeRepo.findById(req.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", req.getEmployeeId()));
        LetterTemplate template = letterTemplateRepo.findById(req.getTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException("LetterTemplate", req.getTemplateId()));
        String body = StringFormatUtil.interpolate(template.getBodyTemplate(), Map.of(
                "employeeName", StringFormatUtil.nullToEmpty(emp.getFullName()),
                "employeeCode", StringFormatUtil.nullToEmpty(emp.getEmployeeCode()),
                "designation", desigName(emp.getDesignationId()),
                "department", deptName(emp.getDepartmentId()),
                "date", DateTimeUtil.formatDate(LocalDate.now()),
                "purpose", StringFormatUtil.nullToEmpty(req.getPurpose())
        ));
        return renderLetterPdf(template.getName(), emp, body, "HR-LTR-" + req.getId());
    }

    @Transactional(readOnly = true)
    public byte[] generatePayrollRunReportPdf(Long runId) {
        PayrollRun run = payrollRunRepo.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", runId));
        List<PayrollLine> lines = payrollLineRepo.findByRunIdOrderByEmployeeIdAsc(runId);

        return writePdf(PageSize.A4.rotate(), "Payroll Run #" + run.getRunNumber(), (doc) -> {
            doc.add(PdfTheme.banner(orgName(), "Payroll Run Summary — #" + run.getRunNumber(),
                    "Status: " + run.getStatus() + "  |  Employees: " + run.getEmployeeCount()
                            + "  |  Net Total: INR " + fmtMoney(run.getTotalNet())));

            PdfPTable table = new PdfPTable(new float[]{1.2f, 2.5f, 1.1f, 1.4f, 1.4f, 1.4f, 1.4f});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.addCell(PdfTheme.headerCell("Code", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Employee", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Paid Days", Element.ALIGN_RIGHT));
            table.addCell(PdfTheme.headerCell("Gross", Element.ALIGN_RIGHT));
            table.addCell(PdfTheme.headerCell("Earnings", Element.ALIGN_RIGHT));
            table.addCell(PdfTheme.headerCell("Deductions", Element.ALIGN_RIGHT));
            table.addCell(PdfTheme.headerCell("Net Pay", Element.ALIGN_RIGHT));

            int idx = 0;
            for (PayrollLine l : lines) {
                boolean stripe = idx++ % 2 == 1;
                Employee emp = employeeRepo.findById(l.getEmployeeId()).orElse(null);
                table.addCell(PdfTheme.dataCell(emp != null ? emp.getEmployeeCode() : "#" + l.getEmployeeId(), Element.ALIGN_LEFT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(emp != null ? emp.getFullName() : "Employee #" + l.getEmployeeId(), Element.ALIGN_LEFT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(String.valueOf(l.getPaidDays()), Element.ALIGN_RIGHT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(fmtMoney(l.getGrossAmount()), Element.ALIGN_RIGHT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(fmtMoney(l.getEarnings()), Element.ALIGN_RIGHT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(fmtMoney(l.getDeductions()), Element.ALIGN_RIGHT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(fmtMoney(l.getNetAmount()), Element.ALIGN_RIGHT, stripe, PdfTheme.BODY_BOLD));
            }
            doc.add(table);
        });
    }

    @Transactional(readOnly = true)
    public byte[] generatePayrollRunPayslipsZip(Long runId) {
        payrollRunRepo.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", runId));
        List<Payslip> payslips = payslipRepo.findByRunIdOrderByEmployeeIdAsc(runId);
        if (payslips.isEmpty()) throw new BusinessException("No payslips found for payroll run #" + runId);

        Map<String, byte[]> files = new LinkedHashMap<>();
        for (Payslip p : payslips) {
            Employee emp = employeeRepo.findById(p.getEmployeeId()).orElse(null);
            if (emp == null) continue;
            PayrollLine line = payrollLineRepo.findById(p.getPayrollLineId()).orElse(null);
            String name = String.format("payslip-%s-%d-%02d.pdf", emp.getEmployeeCode(), p.getPeriodYear(), p.getPeriodMonth());
            files.put(name, renderPayslip(p, emp, line));
        }
        return ZipArchiveUtil.createZip(files);
    }

    @Transactional(readOnly = true)
    public byte[] generateAuditSecurityReportPdf(int days) {
        int window = Math.max(1, Math.min(90, days));
        LocalDateTime since = LocalDateTime.now().minusDays(window);
        long total = auditLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), since));
        long failed = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "USER_LOGIN_FAILED")));
        long lockouts = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "ACCOUNT_LOCKED")));
        long denied = auditLogRepo.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), since), cb.equal(r.get("action"), "ACCESS_DENIED")));
        long sensitive = sensitiveAccessLogRepo.count((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), since));
        List<AuditLog> recent = auditLogRepo.findAll(
                (r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), since),
                PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "id"))).getContent();

        return writePdf(PageSize.A4.rotate(), "Security Audit Report", (doc) -> {
            doc.add(PdfTheme.banner(orgName(), "Security & Audit Compliance Report",
                    "Window: Last " + window + " days  |  Generated: " + DateTimeUtil.formatDateTime(LocalDateTime.now())));

            PdfPTable kpi = new PdfPTable(5);
            kpi.setWidthPercentage(100);
            kpi.setSpacingAfter(14);
            addKpi(kpi, "Total Events", String.valueOf(total));
            addKpi(kpi, "Failed Logins", String.valueOf(failed));
            addKpi(kpi, "Account Lockouts", String.valueOf(lockouts));
            addKpi(kpi, "Access Denied", String.valueOf(denied));
            addKpi(kpi, "Sensitive Reads", String.valueOf(sensitive));
            doc.add(kpi);

            doc.add(PdfTheme.sectionHeading("Recent Audit Events (Top 50)"));
            PdfPTable table = new PdfPTable(new float[]{1.8f, 1.3f, 2f, 1.5f, 3.4f, 1.3f});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.addCell(PdfTheme.headerCell("Timestamp", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Actor", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Action", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Entity", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("Description", Element.ALIGN_LEFT));
            table.addCell(PdfTheme.headerCell("IP Address", Element.ALIGN_LEFT));

            int idx = 0;
            for (AuditLog log : recent) {
                boolean stripe = idx++ % 2 == 1;
                Font actionFont = (log.getAction().contains("DENIED") || log.getAction().contains("FAILED") || log.getAction().contains("LOCKED"))
                        ? FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, PdfTheme.ROSE_TEXT)
                        : PdfTheme.BODY_BOLD;
                table.addCell(PdfTheme.dataCell(DateTimeUtil.formatDateTime(log.getCreatedAt()), Element.ALIGN_LEFT, stripe, PdfTheme.SMALL));
                table.addCell(PdfTheme.dataCell(log.getActor(), Element.ALIGN_LEFT, stripe, PdfTheme.BODY));
                table.addCell(PdfTheme.dataCell(log.getAction(), Element.ALIGN_LEFT, stripe, actionFont));
                table.addCell(PdfTheme.dataCell(log.getEntityType(), Element.ALIGN_LEFT, stripe, PdfTheme.SMALL));
                table.addCell(PdfTheme.dataCell(StringFormatUtil.safeTruncate(log.getDescription(), 120), Element.ALIGN_LEFT, stripe, PdfTheme.SMALL));
                table.addCell(PdfTheme.dataCell(log.getIpAddress(), Element.ALIGN_LEFT, stripe, PdfTheme.SMALL));
            }
            doc.add(table);
        });
    }

    @Transactional(readOnly = true)
    public byte[] generateTrainingCertificatePdf(Long assignmentId) {
        CourseAssignment assignment = courseAssignmentRepo.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("CourseAssignment", assignmentId));
        if (!"COMPLETED".equalsIgnoreCase(assignment.getStatus())) {
            throw new BusinessException("Certificate is available only after completing the course.");
        }
        Employee emp = employeeRepo.findById(assignment.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", assignment.getEmployeeId()));
        Course course = courseRepo.findById(assignment.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course", assignment.getCourseId()));

        return writePdf(PageSize.A4.rotate(), "Certificate - " + course.getCode(), (doc) -> {
            PdfPTable frame = new PdfPTable(1);
            frame.setWidthPercentage(100);
            PdfPCell card = new PdfPCell();
            card.setBorderColor(PdfTheme.AMBER);
            card.setBorderWidth(4f);
            card.setPadding(42);
            card.setHorizontalAlignment(Element.ALIGN_CENTER);

            Paragraph org = new Paragraph(orgName().toUpperCase(),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, PdfTheme.AMBER));
            org.setAlignment(Element.ALIGN_CENTER);
            card.addElement(org);

            Paragraph heading = new Paragraph("CERTIFICATE OF COMPLETION",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 28, PdfTheme.NAVY));
            heading.setAlignment(Element.ALIGN_CENTER);
            heading.setSpacingBefore(14);
            card.addElement(heading);

            Paragraph sub = new Paragraph("This certifies that", FontFactory.getFont(FontFactory.HELVETICA, 13, PdfTheme.SLATE_MUTED));
            sub.setAlignment(Element.ALIGN_CENTER);
            sub.setSpacingBefore(22);
            card.addElement(sub);

            Paragraph name = new Paragraph(emp.getFullName(),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 26, PdfTheme.SLATE_DARK));
            name.setAlignment(Element.ALIGN_CENTER);
            name.setSpacingBefore(8);
            card.addElement(name);

            Paragraph coursePara = new Paragraph("has successfully completed the training course\n\"" + course.getTitle() + "\"",
                    FontFactory.getFont(FontFactory.HELVETICA, 14, PdfTheme.SLATE_DARK));
            coursePara.setAlignment(Element.ALIGN_CENTER);
            coursePara.setSpacingBefore(14);
            coursePara.setLeading(22f);
            card.addElement(coursePara);

            String meta = String.format("Course Code: %s  |  Duration: %d hrs  |  Issued: %s  |  Certificate ID: CERT-%d",
                    course.getCode(), course.getDurationHours(), DateTimeUtil.formatDate(LocalDate.now()), assignment.getId());
            Paragraph footer = new Paragraph(meta, FontFactory.getFont(FontFactory.HELVETICA, 10, PdfTheme.SLATE_MUTED));
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(34);
            card.addElement(footer);

            frame.addCell(card);
            doc.add(frame);
        });
    }

    private void addKpi(PdfPTable table, String label, String value) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(PdfTheme.ZEBRA);
        c.setBorderColor(PdfTheme.BORDER);
        c.setPadding(10);
        c.addElement(new Paragraph(label.toUpperCase(), PdfTheme.SMALL));
        c.addElement(new Paragraph(value, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, PdfTheme.NAVY)));
        table.addCell(c);
    }

    private byte[] writePdf(Rectangle pageSize, String label, PdfBodyWriter writerFn) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(pageSize, 32, 32, 32, 42);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new PdfTheme.FooterPageEvent(label));
            doc.addTitle(label);
            doc.addCreator("Organization HRMS Portal");
            doc.open();
            writerFn.write(doc);
            doc.close();
        } catch (Exception ex) {
            throw new BusinessException("Failed to generate PDF: " + ex.getMessage());
        }
        return out.toByteArray();
    }

    @FunctionalInterface
    private interface PdfBodyWriter {
        void write(Document doc) throws Exception;
    }

    private String orgName() {
        return orgRepo.findAll().stream().findFirst().map(OrganizationProfile::getName).orElse("Organization HRMS Portal");
    }

    private String deptName(Long id) {
        if (id == null) return "—";
        return departmentRepo.findById(id).map(Department::getName).orElse("#" + id);
    }

    private String desigName(Long id) {
        if (id == null) return "—";
        return designationRepo.findById(id).map(Designation::getName).orElse("#" + id);
    }

    private String locName(Long id) {
        if (id == null) return "—";
        return locationRepo.findById(id).map(Location::getName).orElse("#" + id);
    }

    private String fmtMoney(BigDecimal val) {
        return String.format("%,.2f", val == null ? BigDecimal.ZERO : val);
    }
}
