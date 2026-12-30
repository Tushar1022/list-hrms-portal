package com.hrms.studio;

import com.hrms.common.BusinessException;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public enum DocumentType {

    OFFER_LETTER("EMP-001", "Offer Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Formal employment offer with compensation, role and joining conditions", false, "DOCUMENT.STUDIO.GENERATE"),
    APPOINTMENT_LETTER("EMP-002", "Appointment Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Official appointment confirmation issued upon joining", false, "EMPLOYEE.VIEW.OWN"),
    JOINING_CONFIRMATION("EMP-003", "Joining Confirmation", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Acknowledgement of onboarding completion and joining formalities", false, "EMPLOYEE.VIEW.OWN"),
    PROBATION_CONFIRMATION("EMP-004", "Probation Confirmation Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Confirms successful completion of the probation period", false, "EMPLOYEE.VIEW.OWN"),
    PROBATION_EXTENSION("EMP-005", "Probation Extension Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Notifies extension of the probationary assessment window", true, "EMPLOYEE.VIEW.OWN"),
    PROMOTION_LETTER("EMP-006", "Promotion Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Communicates grade, designation and compensation change on promotion", true, "EMPLOYEE.VIEW.OWN"),
    TRANSFER_LETTER("EMP-007", "Transfer Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Official intimation of location, department or reporting-line transfer", false, "EMPLOYEE.VIEW.OWN"),
    SALARY_REVISION_LETTER("EMP-008", "Salary Revision Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Detailed revised compensation structure with effective date", true, "PAYROLL.VIEW.OWN"),
    SHOW_CAUSE_NOTICE("EMP-009", "Show Cause Notice", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Formal disciplinary notice requesting a written explanation", true, "EMPLOYEE.VIEW.OWN"),
    WARNING_LETTER("EMP-010", "Warning Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Written warning recording conduct or performance concerns", true, "EMPLOYEE.VIEW.OWN"),
    RELIEVING_LETTER("EMP-011", "Relieving Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Confirms release from duties on the last working day", false, "EMPLOYEE.VIEW.OWN"),
    RESIGNATION_ACCEPTANCE("EMP-012", "Resignation Acceptance Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Formal acceptance of resignation and exit handover instructions", false, "EMPLOYEE.VIEW.OWN"),
    EXPERIENCE_LETTER("EMP-013", "Experience Letter", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Certifies tenure, roles held and nature of employment", false, "DOCUMENT.STUDIO.GENERATE"),
    SERVICE_CERTIFICATE("EMP-014", "Service Certificate", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Certificate of service with dates and employment record", false, "DOCUMENT.STUDIO.GENERATE"),
    NOC("EMP-015", "No Objection Certificate", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "No-objection certificate for external visa, loan or statutory use", false, "DOCUMENT.STUDIO.GENERATE"),
    EMPLOYEE_ID_CARD("EMP-016", "Employee Identity Card", DocumentCategory.EMPLOYMENT, DocumentFormat.PDF,
            "Corporate identity card with employee code, department and emergency details", true, "EMPLOYEE.VIEW.OWN"),

    PAYSLIP("PAY-001", "Salary Payslip", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Monthly salary statement with earnings, deductions and net payable", true, "PAYROLL.VIEW.OWN"),
    SALARY_CERTIFICATE("PAY-002", "Salary Certificate", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Certified statement of current and year-to-date compensation", true, "PAYROLL.VIEW.OWN"),
    INCOME_TAX_SUMMARY("PAY-003", "Income Tax Summary", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Annual income and tax deduction summary for the financial year", true, "PAYROLL.VIEW.OWN"),
    PAYROLL_REGISTER("PAY-004", "Payroll Register", DocumentCategory.PAYROLL, DocumentFormat.XLSX,
            "Consolidated period-wise payroll sheet for all processed employees", true, "PAYROLL.VIEW.ALL"),
    LEAVE_ENCASHMENT_STATEMENT("PAY-005", "Leave Encashment Statement", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Encashable leave balance and monetary settlement calculation", true, "PAYROLL.VIEW.OWN"),
    FINAL_SETTLEMENT_STATEMENT("PAY-006", "Final Settlement Statement", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Full-and-final settlement breakdown on separation", true, "PAYROLL.VIEW.OWN"),
    BONUS_LETTER("PAY-007", "Bonus Intimation Letter", DocumentCategory.PAYROLL, DocumentFormat.PDF,
            "Intimation of performance or festive bonus award", true, "PAYROLL.VIEW.OWN"),

    ATTENDANCE_STATEMENT("LAT-001", "Attendance Statement", DocumentCategory.LEAVE_ATTENDANCE, DocumentFormat.PDF,
            "Period-wise attendance log with present, absent and late counts", false, "ATTENDANCE.VIEW.OWN"),
    LEAVE_STATEMENT("LAT-002", "Leave Statement", DocumentCategory.LEAVE_ATTENDANCE, DocumentFormat.PDF,
            "Leave entitlement, consumption and closing balance statement", false, "LEAVE.VIEW.OWN"),
    HOLIDAY_LIST("LAT-003", "Holiday List", DocumentCategory.LEAVE_ATTENDANCE, DocumentFormat.XLSX,
            "Calendar year list of approved organisation holidays", false, "DOCUMENT.STUDIO.VIEW"),
    SHIFT_ROSTER_SHEET("LAT-004", "Shift Roster Sheet", DocumentCategory.LEAVE_ATTENDANCE, DocumentFormat.XLSX,
            "Employee shift assignment and reporting schedule", false, "SCHEDULE.VIEW"),
    LEAVE_APPROVAL_FORM("LAT-005", "Leave Approval Form", DocumentCategory.LEAVE_ATTENDANCE, DocumentFormat.PDF,
            "Leave request approval record for manager and HR sign-off", false, "LEAVE.VIEW.OWN"),

    TRAINING_CERTIFICATE("OPS-001", "Training Certificate", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Certificate of completion for an assigned training course", false, "TRAINING.VIEW"),
    ONBOARDING_CHECKLIST("OPS-002", "Onboarding Checklist", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Pre-joining and induction task completion status", false, "ONBOARDING.VIEW"),
    EXIT_CLEARANCE_CHECKLIST("OPS-003", "Exit Clearance Checklist", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Department-wise clearance sign-off record for separating employees", false, "EXIT.VIEW"),
    PERFORMANCE_APPRAISAL_SUMMARY("OPS-004", "Performance Appraisal Summary", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Appraisal cycle outcome summary and development notes", true, "PERFORMANCE.VIEW.OWN"),
    POLICY_ACKNOWLEDGEMENT("OPS-005", "Policy Acknowledgement", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Employee acknowledgement of HR policies and code of conduct", false, "DOCUMENT.STUDIO.GENERATE"),
    ASSET_HANDOVER_FORM("OPS-006", "Asset Handover Form", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "IT and corporate asset issue or return handover record", false, "ASSET.VIEW"),
    REIMBURSEMENT_CLAIM_FORM("OPS-007", "Reimbursement Claim Form", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Expense claim summary with approval and payment details", true, "REIMBURSEMENT.VIEW.OWN"),
    HR_REQUEST_FORM("OPS-008", "HR Service Request Form", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Formal HR service request record with resolution status", false, "HR_REQUEST.VIEW.OWN"),
    INTERVIEW_SCORECARD("OPS-009", "Interview Scorecard", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Structured candidate evaluation and interview feedback record", true, "RECRUITMENT.VIEW"),
    APPROVAL_MEMO("OPS-010", "Approval Memo", DocumentCategory.OPERATIONS, DocumentFormat.PDF,
            "Internal approval memorandum for HR decisions and exceptions", false, "DOCUMENT.STUDIO.GENERATE"),

    HEADCOUNT_REPORT("ANA-001", "Headcount Report", DocumentCategory.ANALYTICS, DocumentFormat.XLSX,
            "Workforce strength by department, location and employment status", true, "REPORT.VIEW"),
    ATTRITION_REPORT("ANA-002", "Attrition Report", DocumentCategory.ANALYTICS, DocumentFormat.XLSX,
            "Separation trends, exit reasons and attrition rate overview", true, "REPORT.VIEW"),
    LEAVE_BALANCE_REPORT("ANA-003", "Leave Balance Report", DocumentCategory.ANALYTICS, DocumentFormat.XLSX,
            "Organisation-wide leave entitlement and utilisation report", false, "REPORT.VIEW"),
    REIMBURSEMENT_REPORT("ANA-004", "Reimbursement Report", DocumentCategory.ANALYTICS, DocumentFormat.XLSX,
            "Expense claims and disbursement summary by employee and status", true, "REPORT.VIEW"),
    AUDIT_COMPLIANCE_REPORT("ANA-005", "Audit & Compliance Report", DocumentCategory.ANALYTICS, DocumentFormat.PDF,
            "Sensitive access and audit event compliance summary", true, "AUDIT.VIEW.ALL"),
    CUSTOM_LETTER("ANA-006", "Custom Letter", DocumentCategory.ANALYTICS, DocumentFormat.PDF,
            "Template-driven custom correspondence with custom overrides", false, "DOCUMENT.STUDIO.GENERATE");

    private final String code;
    private final String label;
    private final DocumentCategory category;
    private final DocumentFormat defaultFormat;
    private final String description;
    private final boolean sensitive;
    private final String permissionHint;

    DocumentType(String code, String label, DocumentCategory category, DocumentFormat defaultFormat,
                 String description, boolean sensitive, String permissionHint) {
        this.code = code;
        this.label = label;
        this.category = category;
        this.defaultFormat = defaultFormat;
        this.description = description;
        this.sensitive = sensitive;
        this.permissionHint = permissionHint;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public DocumentCategory category() {
        return category;
    }

    public DocumentFormat defaultFormat() {
        return defaultFormat;
    }

    public String description() {
        return description;
    }

    public boolean sensitive() {
        return sensitive;
    }

    public String permissionHint() {
        return permissionHint;
    }

    public Map<String, Object> metadata() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", code);
        map.put("name", name());
        map.put("label", label);
        map.put("category", category.name());
        map.put("defaultFormat", defaultFormat.name());
        map.put("description", description);
        map.put("sensitive", sensitive);
        map.put("permissionHint", permissionHint);
        map.put("supportedFormats", List.of(
                DocumentFormat.PDF.name(), DocumentFormat.HTML.name(),
                DocumentFormat.CSV.name(), DocumentFormat.XLSX.name()));
        return map;
    }

    public static DocumentType from(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("documentType is required");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(t -> t.name().equals(normalized) || t.code.equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Unknown document type: " + value));
    }

    public static Map<DocumentCategory, List<Map<String, Object>>> catalogGrouped() {
        Map<DocumentCategory, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (DocumentCategory category : DocumentCategory.values()) {
            grouped.put(category, Arrays.stream(values())
                    .filter(t -> t.category == category)
                    .map(DocumentType::metadata)
                    .toList());
        }
        return grouped;
    }
}
