package com.hrms.studio;

import com.hrms.employee.Employee;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.lifecycle.OnboardingTask;
import com.hrms.payroll.EmployeeSalary;
import com.hrms.payroll.Payslip;
import com.hrms.util.DateTimeUtil;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class EmploymentDocumentBuilder implements DocumentBuilder {

    private static final Set<DocumentType> TYPES = Set.of(
            DocumentType.OFFER_LETTER, DocumentType.APPOINTMENT_LETTER, DocumentType.JOINING_CONFIRMATION,
            DocumentType.PROBATION_CONFIRMATION, DocumentType.PROBATION_EXTENSION, DocumentType.PROMOTION_LETTER,
            DocumentType.TRANSFER_LETTER, DocumentType.SALARY_REVISION_LETTER, DocumentType.SHOW_CAUSE_NOTICE,
            DocumentType.WARNING_LETTER, DocumentType.RELIEVING_LETTER, DocumentType.RESIGNATION_ACCEPTANCE,
            DocumentType.EXPERIENCE_LETTER, DocumentType.SERVICE_CERTIFICATE, DocumentType.NOC,
            DocumentType.EMPLOYEE_ID_CARD, DocumentType.CUSTOM_LETTER);

    private final StudioDataResolver data;

    public EmploymentDocumentBuilder(StudioDataResolver data) {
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
        Employee emp = data.employee(employeeId).orElse(null);
        return switch (type) {
            case OFFER_LETTER -> offerLetter(b, emp, ov);
            case APPOINTMENT_LETTER -> appointmentLetter(b, emp, ov);
            case JOINING_CONFIRMATION -> joiningConfirmation(b, employeeId, emp, ov);
            case PROBATION_CONFIRMATION -> probationConfirmation(b, emp, ov);
            case PROBATION_EXTENSION -> probationExtension(b, emp, ov);
            case PROMOTION_LETTER -> promotionLetter(b, emp, ov);
            case TRANSFER_LETTER -> transferLetter(b, emp, ov);
            case SALARY_REVISION_LETTER -> salaryRevision(b, employeeId, ov);
            case SHOW_CAUSE_NOTICE -> showCause(b, emp, ov);
            case WARNING_LETTER -> warning(b, emp, ov);
            case RELIEVING_LETTER -> relieving(b, employeeId, emp, ov);
            case RESIGNATION_ACCEPTANCE -> resignationAcceptance(b, employeeId, emp, ov);
            case EXPERIENCE_LETTER -> experience(b, emp, ov);
            case SERVICE_CERTIFICATE -> serviceCertificate(b, emp, ov);
            case NOC -> noc(b, ov);
            case EMPLOYEE_ID_CARD -> idCard(b, employeeId, emp, ov);
            case CUSTOM_LETTER -> customLetter(b, ov);
            default -> b.build();
        };
    }

    private DocumentSpec offerLetter(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        EmployeeSalary salary = emp == null ? null : data.activeSalary(emp.getId());
        String ctc = ov.getOrDefault("annualCtc",
                salary != null && salary.getGrossSalary() != null
                        ? StudioDataResolver.money(salary.getGrossSalary().multiply(java.math.BigDecimal.valueOf(12)))
                        : "As per compensation annexure");
        b.subtitle("Employment Offer · " + today()).title(ov.getOrDefault("title", "Offer of Employment"));
        b.paragraph("We are pleased to offer you employment with " + data.orgName() + " in the position of "
                + ov.getOrDefault("designation", emp == null ? "the agreed role" : data.desigName(emp.getDesignationId()))
                + " in the " + ov.getOrDefault("department", emp == null ? "assigned" : data.deptName(emp.getDepartmentId()))
                + " department. Your proposed date of joining is "
                + ov.getOrDefault("joiningDate", emp == null ? "to be confirmed" : DateTimeUtil.formatDate(emp.getJoiningDate())) + ".");
        b.paragraph("Your annual compensation shall be " + ctc + ", structured in accordance with the organisation's "
                + "salary policy and subject to applicable statutory deductions. This offer is contingent upon "
                + "verification of documents, medical fitness and completion of onboarding formalities.");
        b.keyValues(Map.of(
                "Position", ov.getOrDefault("designation", emp == null ? "—" : data.desigName(emp.getDesignationId())),
                "Department", ov.getOrDefault("department", emp == null ? "—" : data.deptName(emp.getDepartmentId())),
                "Work Location", ov.getOrDefault("location", emp == null ? "—" : data.locName(emp.getLocationId())),
                "Employment Type", ov.getOrDefault("employmentType", emp == null ? "FULL_TIME" : StudioDataResolver.orDash(emp.getEmploymentType())),
                "Annual CTC", ctc,
                "Joining Date", ov.getOrDefault("joiningDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()))));
        b.callout("Kindly confirm your acceptance by signing and returning this letter on or before "
                + ov.getOrDefault("acceptanceBy", "the date stated in the offer email") + ".");
        return b.build();
    }

    private DocumentSpec appointmentLetter(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Official Appointment · " + today());
        b.paragraph("This is to formally confirm your appointment as "
                + (emp == null ? ov.getOrDefault("designation", "Employee") : data.desigName(emp.getDesignationId()))
                + " in the " + (emp == null ? ov.getOrDefault("department", "organisation") : data.deptName(emp.getDepartmentId()))
                + " department with effect from "
                + (emp == null ? ov.getOrDefault("joiningDate", "—") : DateTimeUtil.formatDate(emp.getJoiningDate()))
                + ". You will report to "
                + (emp == null ? ov.getOrDefault("reportingManager", "your department head") : data.managerName(emp))
                + " at " + (emp == null ? ov.getOrDefault("location", "—") : data.locName(emp.getLocationId())) + ".");
        b.paragraph("Your employment is governed by the Employee Handbook, code of conduct and applicable policies "
                + "in force from time to time. Please treat this communication as authoritative proof of appointment.");
        return b.build();
    }

    private DocumentSpec joiningConfirmation(DocumentSpec.Builder b, Long employeeId, Employee emp, Map<String, String> ov) {
        b.subtitle("Onboarding Completion Confirmation · " + today());
        List<OnboardingTask> tasks = data.onboardingTasks(employeeId);
        long completed = tasks.stream().filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())).count();
        b.paragraph("This confirms that " + (emp == null ? "the employee" : emp.getFullName())
                + " has completed the joining formalities and induction programme on "
                + ov.getOrDefault("joiningDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()))
                + ". The employee is now formally onboarded onto the HRMS portal.");
        b.callout("Onboarding tasks completed: " + completed + " of " + tasks.size());
        if (!tasks.isEmpty()) {
            List<List<String>> rows = new ArrayList<>();
            for (OnboardingTask t : tasks) {
                rows.add(List.of(StudioDataResolver.orDash(t.getTaskName()),
                        StudioDataResolver.orDash(t.getAssigneeRole()),
                        DateTimeUtil.formatDate(t.getDueDate()),
                        StudioDataResolver.orDash(t.getStatus())));
            }
            b.table(DocumentTable.of(List.of("Task", "Owner", "Due Date", "Status"), rows));
        }
        return b.build();
    }

    private DocumentSpec probationConfirmation(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Confirmation of Permanent Employment · " + today());
        b.paragraph("Based on your performance review and feedback from your reporting manager, we are pleased to "
                + "confirm your employment with " + data.orgName() + " as a permanent employee effective "
                + ov.getOrDefault("confirmationDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getConfirmationDate()))
                + ". Your probation period stands successfully completed.");
        b.keyValues(Map.of(
                "Joining Date", emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()),
                "Confirmation Date", ov.getOrDefault("confirmationDate", emp == null ? "—" : DateTimeUtil.formatDate(emp.getConfirmationDate())),
                "Tenure at Confirmation", emp == null ? "—" : DateTimeUtil.formatTenure(emp.getJoiningDate(), emp.getConfirmationDate())));
        return b.build();
    }

    private DocumentSpec probationExtension(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Probation Review Outcome · " + today()).watermark("CONFIDENTIAL");
        b.paragraph("Following the periodic probation review, the assessment window for your role has been extended "
                + "until " + ov.getOrDefault("extendedUntil", "a further review date") + ". The objectives for the "
                + "extension period have been shared by your reporting manager and will be reviewed at the end of the term.");
        b.keyValues(Map.of(
                "Original Probation End", ov.getOrDefault("originalEnd", emp == null ? "—" : DateTimeUtil.formatDate(emp.getConfirmationDate())),
                "Extended Until", ov.getOrDefault("extendedUntil", "To be advised"),
                "Review Owner", emp == null ? "—" : data.managerName(emp)));
        b.callout("This extension does not alter your employment status, compensation or statutory benefits.");
        return b.build();
    }

    private DocumentSpec promotionLetter(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Career Progression · " + today());
        b.paragraph("We are delighted to communicate your promotion to the position of "
                + ov.getOrDefault("newDesignation", "the next grade") + " effective "
                + ov.getOrDefault("effectiveDate", today()) + ". This recognition reflects your consistent "
                + "contribution, leadership and impact on team outcomes.");
        b.keyValues(Map.of(
                "Current Designation", emp == null ? "—" : data.desigName(emp.getDesignationId()),
                "New Designation", ov.getOrDefault("newDesignation", "—"),
                "New Grade / Level", ov.getOrDefault("newGrade", "As per revised structure"),
                "Effective Date", ov.getOrDefault("effectiveDate", today()),
                "Revised CTC", ov.getOrDefault("revisedCtc", "As communicated in salary revision letter")));
        return b.build();
    }

    private DocumentSpec transferLetter(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Internal Mobility · " + today());
        String fromLocation = emp == null ? "—" : data.locName(emp.getLocationId());
        String toLocation = ov.getOrDefault("toLocation", "To be advised");
        b.paragraph("In the interest of business needs and your professional development, you are hereby transferred "
                + "from " + fromLocation + " to " + toLocation + " effective "
                + ov.getOrDefault("effectiveDate", today()) + ". Your reporting line and departmental alignment "
                + "will be confirmed by the receiving business unit.");
        b.keyValues(Map.of(
                "From Location", fromLocation,
                "To Location", toLocation,
                "From Department", emp == null ? "—" : data.deptName(emp.getDepartmentId()),
                "To Department", ov.getOrDefault("toDepartment", "To be advised"),
                "Effective Date", ov.getOrDefault("effectiveDate", today()),
                "Reporting Manager", ov.getOrDefault("newReportingManager", emp == null ? "—" : data.managerName(emp))));
        b.callout("Please coordinate the handover of responsibilities prior to the effective date.");
        return b.build();
    }

    private DocumentSpec salaryRevision(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        EmployeeSalary salary = data.activeSalary(employeeId);
        Payslip latest = data.latestPayslip(employeeId);
        String current = latest != null && latest.getGrossAmount() != null
                ? StudioDataResolver.money(latest.getGrossAmount())
                : salary != null && salary.getGrossSalary() != null ? StudioDataResolver.money(salary.getGrossSalary()) : "Not on record";
        String revised = ov.getOrDefault("revisedGross", "As per revised salary structure");
        b.subtitle("Compensation Update · " + today()).watermark("CONFIDENTIAL");
        b.paragraph("Your compensation structure has been reviewed and revised with effect from "
                + ov.getOrDefault("effectiveDate", today()) + ". The details of the revision are set out below.");
        b.keyValues(Map.of(
                "Effective Date", ov.getOrDefault("effectiveDate", today()),
                "Current Gross", current,
                "Revised Gross", revised,
                "Revision Reason", ov.getOrDefault("reason", "Annual compensation review")));
        b.callout("All other terms and conditions of employment remain unchanged.");
        return b.build();
    }

    private DocumentSpec showCause(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Disciplinary Procedural Notice · " + today()).watermark("CONFIDENTIAL");
        b.paragraph("It has been observed that " + ov.getOrDefault("incident", "certain conduct or performance concerns")
                + " require formal clarification. You are hereby called upon to submit a written explanation within "
                + ov.getOrDefault("responseDays", "3") + " working days from the date of receipt of this notice.");
        b.paragraph("Failure to submit a response within the stipulated time may result in further action in "
                + "accordance with the organisation's disciplinary policy. Your response should be addressed to "
                + "the Human Resources Department.");
        b.keyValues(Map.of(
                "Notice Date", today(),
                "Reference Incident", ov.getOrDefault("incident", "As detailed in the respective record"),
                "Response Deadline", ov.getOrDefault("responseDeadline", "Within 3 working days"),
                "Reporting Manager", emp == null ? "—" : data.managerName(emp)));
        return b.build();
    }

    private DocumentSpec warning(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Formal Written Warning · " + today()).watermark("CONFIDENTIAL");
        b.paragraph("Following review of " + ov.getOrDefault("incident", "the reported matter")
                + ", a formal warning is hereby issued and placed on your employee record. You are advised to "
                + "take immediate corrective action and ensure adherence to organisational policies going forward.");
        b.paragraph("This warning is issued without prejudice to other rights available to the organisation under "
                + "the applicable employment terms and policies.");
        b.keyValues(Map.of(
                "Warning Level", ov.getOrDefault("warningLevel", "Written Warning"),
                "Issue Date", today(),
                "Manager", emp == null ? "—" : data.managerName(emp)));
        return b.build();
    }

    private DocumentSpec relieving(DocumentSpec.Builder b, Long employeeId, Employee emp, Map<String, String> ov) {
        ExitRequest exit = data.latestExitRequest(employeeId);
        LocalDate lwd = exit != null && exit.getLastWorkingDate() != null
                ? exit.getLastWorkingDate() : null;
        String lwdText = ov.getOrDefault("lastWorkingDate", lwd == null ? "the date of relieving" : DateTimeUtil.formatDate(lwd));
        b.subtitle("Release from Employment · " + today());
        b.paragraph("This is to certify that " + (emp == null ? "the employee" : emp.getFullName())
                + " was employed with " + data.orgName() + " from "
                + (emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()))
                + " until " + lwdText + " and has been duly relieved of all duties and responsibilities "
                + "on " + lwdText + " after completion of the exit clearance process.");
        b.keyValues(Map.of(
                "Date of Joining", emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate()),
                "Last Working Day", lwdText,
                "Department", emp == null ? "—" : data.deptName(emp.getDepartmentId()),
                "Designation", emp == null ? "—" : data.desigName(emp.getDesignationId()),
                "Clearance Status", ov.getOrDefault("clearanceStatus", "Completed")));
        return b.build();
    }

    private DocumentSpec resignationAcceptance(DocumentSpec.Builder b, Long employeeId, Employee emp, Map<String, String> ov) {
        ExitRequest exit = data.latestExitRequest(employeeId);
        String resignationDate = exit != null ? DateTimeUtil.formatDate(exit.getResignationDate()) : today();
        String lwd = ov.getOrDefault("lastWorkingDate", exit != null ? DateTimeUtil.formatDate(exit.getLastWorkingDate()) : "To be confirmed");
        b.subtitle("Separation Intimation · " + today());
        b.paragraph("We acknowledge receipt of your resignation dated " + resignationDate + " and hereby accept "
                + "your request to separate from the services of " + data.orgName() + ". Your last working day "
                + "will be " + lwd + ", subject to completion of handover and exit clearance formalities.");
        b.keyValues(Map.of(
                "Resignation Date", resignationDate,
                "Last Working Day", lwd,
                "Notice Period", ov.getOrDefault("noticePeriod", "As per employment terms"),
                "Exit Owner", "Human Resources Department"));
        b.callout("Final settlement and relieving documentation will be issued upon closure of all clearance tasks.");
        return b.build();
    }

    private DocumentSpec experience(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        String tenure = emp == null ? "—" : DateTimeUtil.formatTenure(emp.getJoiningDate(),
                ov.containsKey("lastWorkingDate") ? parseDate(ov.get("lastWorkingDate")) : LocalDate.now());
        b.subtitle("Employment Experience Certification · " + today());
        b.paragraph("This is to certify that " + (emp == null ? "the employee" : emp.getFullName())
                + " (Employee Code: " + (emp == null ? "—" : StudioDataResolver.orDash(emp.getEmployeeCode())) + ") "
                + "was employed with " + data.orgName() + " as "
                + (emp == null ? "—" : data.desigName(emp.getDesignationId())) + " in the "
                + (emp == null ? "—" : data.deptName(emp.getDepartmentId())) + " department from "
                + (emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate())) + " to "
                + ov.getOrDefault("lastWorkingDate", "the date of this certificate")
                + ", a total tenure of " + tenure + ".");
        b.paragraph("During this period, the employee discharged duties relating to "
                + ov.getOrDefault("responsibilities", "their assigned role and departmental objectives")
                + " with diligence and professional conduct. This certificate is issued upon request for "
                + "employment, visa or statutory purposes and does not create any continuing obligation.");
        return b.build();
    }

    private DocumentSpec serviceCertificate(DocumentSpec.Builder b, Employee emp, Map<String, String> ov) {
        b.subtitle("Certificate of Service · " + today());
        b.paragraph("Certified that " + (emp == null ? "the employee" : emp.getFullName())
                + " served " + data.orgName() + " in the capacity of "
                + (emp == null ? "—" : data.desigName(emp.getDesignationId())) + " from "
                + (emp == null ? "—" : DateTimeUtil.formatDate(emp.getJoiningDate())) + " until "
                + ov.getOrDefault("lastWorkingDate", "the date of issue") + ".");
        b.keyValues(Map.of(
                "Employee Code", emp == null ? "—" : StudioDataResolver.orDash(emp.getEmployeeCode()),
                "Department", emp == null ? "—" : data.deptName(emp.getDepartmentId()),
                "Location", emp == null ? "—" : data.locName(emp.getLocationId()),
                "Duration", emp == null ? "—" : DateTimeUtil.formatTenure(emp.getJoiningDate(),
                        ov.containsKey("lastWorkingDate") ? parseDate(ov.get("lastWorkingDate")) : LocalDate.now())));
        return b.build();
    }

    private DocumentSpec noc(DocumentSpec.Builder b, Map<String, String> ov) {
        b.subtitle("No Objection Certificate · " + today());
        b.paragraph("This is to certify that " + data.orgName() + " has no objection to "
                + ov.getOrDefault("employeeName", "the employee") + " pursuing "
                + ov.getOrDefault("purpose", "the stated personal or official purpose")
                + ", subject to compliance with applicable company policies and statutory requirements.");
        b.keyValues(Map.of(
                "Purpose", ov.getOrDefault("purpose", "As stated by the employee"),
                "Valid Until", ov.getOrDefault("validUntil", "90 days from issue"),
                "Issued On", today()));
        return b.build();
    }

    private DocumentSpec idCard(DocumentSpec.Builder b, Long employeeId, Employee emp, Map<String, String> ov) {
        b.subtitle("Corporate Identity Card · Valid " + ov.getOrDefault("validUntil", "until separation"))
                .showSignature(false).callout("If found, please return to the Human Resources Department, " + data.orgName() + ".");
        Map<String, String> kv = new LinkedHashMap<>();
        kv.put("Employee Name", emp == null ? ov.getOrDefault("employeeName", "—") : StudioDataResolver.orDash(emp.getFullName()));
        kv.put("Employee Code", emp == null ? "—" : StudioDataResolver.orDash(emp.getEmployeeCode()));
        kv.put("Designation", emp == null ? "—" : data.desigName(emp.getDesignationId()));
        kv.put("Department", emp == null ? "—" : data.deptName(emp.getDepartmentId()));
        kv.put("Location", emp == null ? "—" : data.locName(emp.getLocationId()));
        kv.put("Work Email", emp == null ? "—" : StudioDataResolver.orDash(emp.getWorkEmail()));
        kv.put("Mobile", emp == null ? "—" : StudioDataResolver.orDash(emp.getMobile()));
        kv.put("Blood Group", emp == null ? "—" : StudioDataResolver.orDash(emp.getBloodGroup()));
        kv.put("Emergency Contact", ov.getOrDefault("emergencyContact", "As recorded in employee master"));
        kv.put("Issued Date", today());
        b.keyValues(kv);
        b.metadata("employeeId", employeeId == null ? "" : employeeId.toString());
        return b.build();
    }

    private DocumentSpec customLetter(DocumentSpec.Builder b, Map<String, String> ov) {
        b.subtitle(ov.getOrDefault("subtitle", "Official Correspondence · " + today()));
        if (ov.containsKey("subject")) b.paragraph("Subject: " + ov.get("subject"));
        return b.build();
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (Exception ex) {
            return LocalDate.now();
        }
    }
}
