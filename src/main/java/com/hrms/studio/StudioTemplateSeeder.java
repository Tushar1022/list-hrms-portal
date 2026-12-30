package com.hrms.studio;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class StudioTemplateSeeder implements ApplicationRunner {

    private final StudioDocumentTemplateRepository repo;

    public StudioTemplateSeeder(StudioDocumentTemplateRepository repo) {
        this.repo = repo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (StudioDocumentTemplate template : defaults()) {
            if (repo.findByCode(template.getCode()).isEmpty()) {
                repo.save(template);
            }
        }
    }

    private List<StudioDocumentTemplate> defaults() {
        return List.of(
                template("STD_OFFER_LETTER", "Standard Offer of Employment", DocumentType.OFFER_LETTER,
                        "{{organizationName}} · Human Resources",
                        "Dear {{employeeName}},\n\n"
                                + "We are pleased to offer you the position of {{designation}} in the {{department}} department "
                                + "at {{organizationName}}, reporting to {{reportingManager}}. Your proposed joining date is "
                                + "{{joiningDate}} and the place of work will be {{location}}.\n\n"
                                + "Your employment shall be governed by the terms of the appointment letter, the employee handbook, "
                                + "and applicable company policies. Compensation and benefits will be communicated separately "
                                + "in your salary annexure. Please confirm your acceptance on or before the date stated above.\n\n"
                                + "We look forward to welcoming you to our team.",
                        "This offer is subject to verification of documents and background checks.", "#0B2545"),
                template("STD_APPOINTMENT_LETTER", "Formal Appointment Letter", DocumentType.APPOINTMENT_LETTER,
                        "{{organizationName}} · Appointment & Confirmation",
                        "Dear {{employeeName}},\n\n"
                                + "With reference to your acceptance of our offer, {{organizationName}} hereby appoints you as "
                                + "{{designation}} in the {{department}} department with effect from {{joiningDate}}. "
                                + "You will be based at {{location}} and will report to {{reportingManager}}.\n\n"
                                + "Your employment is classified as {{employmentType}} and is subject to the service rules, "
                                + "confidentiality obligations, and code of conduct of the organization. Your salary structure "
                                + "is detailed in the enclosed annexure.\n\n"
                                + "We wish you a productive and rewarding tenure with us.",
                        "Please sign and return the duplicate copy as acknowledgement of receipt.", "#16406F"),
                template("STD_PROBATION_CONFIRMATION", "Probation Confirmation Letter", DocumentType.PROBATION_CONFIRMATION,
                        "{{organizationName}} · Employee Lifecycle",
                        "Dear {{employeeName}},\n\n"
                                + "Based on your performance review and contributions since {{joiningDate}}, the management of "
                                + "{{organizationName}} is pleased to confirm your appointment as {{designation}} in the "
                                + "{{department}} department effective {{confirmationDate}}. Your services are now confirmed "
                                + "in accordance with the terms and conditions of your employment.\n\n"
                                + "Your continuing growth and commitment are appreciated.",
                        "All other terms of your employment remain unchanged.", "#D97706"),
                template("STD_PROMOTION_LETTER", "Promotion & Elevation Letter", DocumentType.PROMOTION_LETTER,
                        "{{organizationName}} · Career Progression",
                        "Dear {{employeeName}},\n\n"
                                + "The management is pleased to inform you that you have been promoted to the position of "
                                + "{{designation}} in the {{department}} department. This recognition reflects your "
                                + "consistent performance, leadership, and contribution to {{organizationName}}.\n\n"
                                + "The revised designation and compensation shall take effect from {{effectiveDate}}. "
                                + "Your reporting lines and responsibilities will be reviewed with {{reportingManager}}.",
                        "Congratulations on this well-deserved advancement.", "#059669"),
                template("STD_RELIEVING_LETTER", "Relieving Letter", DocumentType.RELIEVING_LETTER,
                        "{{organizationName}} · Exit Formalities",
                        "Dear {{employeeName}},\n\n"
                                + "This is to certify that you have been relieved from your duties as {{designation}} in the "
                                + "{{department}} department with effect from {{lastWorkingDay}} upon completion of all "
                                + "prescribed exit formalities and handover obligations.\n\n"
                                + "We thank you for your service and wish you success in your future endeavours.",
                        "Issued upon completion of exit clearance.", "#B91C1C"),
                template("STD_EXPERIENCE_LETTER", "Service Experience Certificate", DocumentType.EXPERIENCE_LETTER,
                        "{{organizationName}} · Service Record",
                        "To Whom It May Concern,\n\n"
                                + "This is to certify that {{employeeName}} (Employee Code: {{employeeCode}}) was employed "
                                + "with {{organizationName}} as {{designation}} in the {{department}} department from "
                                + "{{joiningDate}} until {{lastWorkingDay}}. During this tenure, the employee discharged "
                                + "their responsibilities with diligence and professionalism.\n\n"
                                + "We confirm that all dues and statutory obligations were settled at the time of separation.",
                        "Issued at the request of the employee for official purposes.", "#16406F"),
                template("STD_PAYSLIP", "Monthly Payslip Summary", DocumentType.PAYSLIP,
                        "{{organizationName}} · Payroll & Compensation",
                        "This payslip for {{payrollMonth}} is issued to {{employeeName}} ({{employeeCode}}) "
                                + "for the {{department}} department. The detailed earnings, statutory deductions, "
                                + "and net payable amount are provided in the attached statement.\n\n"
                                + "Please verify the particulars and contact the HR Payroll Desk within seven working days "
                                + "in case of any discrepancy.",
                        "Confidential: contains compensation information.", "#0B2545"),
                template("STD_SALARY_CERTIFICATE", "Salary & Employment Certificate", DocumentType.SALARY_CERTIFICATE,
                        "{{organizationName}} · Compensation Verification",
                        "To Whom It May Concern,\n\n"
                                + "This certifies that {{employeeName}}, holding the position of {{designation}} in the "
                                + "{{department}} department since {{joiningDate}}, draws a gross monthly compensation of "
                                + "{{grossSalary}} as per the records maintained by {{organizationName}}.\n\n"
                                + "This certificate is issued solely for official verification purposes.",
                        "Not valid for litigation or third-party financial guarantees.", "#D97706"),
                template("STD_NOC", "No Objection Certificate", DocumentType.NOC,
                        "{{organizationName}} · Employee Clearance",
                        "To Whom It May Concern,\n\n"
                                + "{{organizationName}} has no objection to {{employeeName}} ({{employeeCode}}, "
                                + "{{designation}}, {{department}}) availing the requested personal or official purpose "
                                + "as stated in the accompanying application. All pending organisational dues and "
                                + "handover obligations have been verified as on {{date}}.\n\n"
                                + "This certificate is issued without prejudice to the terms of employment.",
                        "Valid for the stated purpose only.", "#059669"),
                template("STD_POLICY_ACKNOWLEDGEMENT", "Policy Acknowledgement Form", DocumentType.POLICY_ACKNOWLEDGEMENT,
                        "{{organizationName}} · Governance & Compliance",
                        "I, {{employeeName}} ({{employeeCode}}), acknowledge that I have received, read, and understood "
                                + "the {{policyName}} of {{organizationName}}, including its effective date and "
                                + "applicable service rules. I agree to comply with the policy and its subsequent "
                                + "amendments communicated through official channels.",
                        "Signed acknowledgement retained in the employee service record.", "#16406F"),
                template("STD_TRAINING_CERTIFICATE", "Training Completion Certificate", DocumentType.TRAINING_CERTIFICATE,
                        "{{organizationName}} · Learning & Development",
                        "This is to certify that {{employeeName}} ({{employeeCode}}) has successfully completed the "
                                + "training programme \"{{courseName}}\" organised by {{organizationName}} on "
                                + "{{completionDate}}, demonstrating attendance and satisfactory completion of all "
                                + "assessments and coursework.",
                        "Issued by the Learning & Development Cell.", "#059669"),
                template("STD_CUSTOM_LETTER", "Editable Custom HR Letter", DocumentType.CUSTOM_LETTER,
                        "{{organizationName}} · Human Resources Correspondence",
                        "Dear {{employeeName}},\n\n"
                                + "{{letterBody}}\n\n"
                                + "For any clarification, please reach out to the Human Resources Department at "
                                + "{{organizationName}}.",
                        "System-generated correspondence; verify authenticity using the reference number.", "#0B2545")
        );
    }

    private StudioDocumentTemplate template(String code, String name, DocumentType type,
                                            String header, String body, String footer, String accent) {
        StudioDocumentTemplate t = new StudioDocumentTemplate();
        t.setCode(code);
        t.setName(name);
        t.setDocumentType(type);
        t.setSubject(type.label() + " — " + name);
        t.setHeaderText(header);
        t.setBodyTemplate(body);
        t.setFooterText(footer);
        t.setShowLetterhead(true);
        t.setShowQrVerification(true);
        t.setShowSignature(true);
        t.setAccentColor(accent);
        t.setVersion(1);
        return t;
    }
}
