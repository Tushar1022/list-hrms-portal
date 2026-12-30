package com.hrms.studio;

import com.hrms.employee.Employee;
import com.hrms.exitmanagement.ClearanceTask;
import com.hrms.exitmanagement.ExitRequest;
import com.hrms.lifecycle.OnboardingTask;
import com.hrms.reimbursement.ExpenseClaim;
import com.hrms.request.HRRequest;
import com.hrms.training.Course;
import com.hrms.training.CourseAssignment;
import com.hrms.util.DateTimeUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class OperationsDocumentBuilder implements DocumentBuilder {

    private static final Set<DocumentType> TYPES = Set.of(
            DocumentType.TRAINING_CERTIFICATE, DocumentType.ONBOARDING_CHECKLIST,
            DocumentType.EXIT_CLEARANCE_CHECKLIST, DocumentType.PERFORMANCE_APPRAISAL_SUMMARY,
            DocumentType.POLICY_ACKNOWLEDGEMENT, DocumentType.ASSET_HANDOVER_FORM,
            DocumentType.REIMBURSEMENT_CLAIM_FORM, DocumentType.HR_REQUEST_FORM,
            DocumentType.INTERVIEW_SCORECARD, DocumentType.APPROVAL_MEMO);

    private final StudioDataResolver data;

    public OperationsDocumentBuilder(StudioDataResolver data) {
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
            case TRAINING_CERTIFICATE -> trainingCertificate(b, employeeId, ov, referenceNo);
            case ONBOARDING_CHECKLIST -> onboardingChecklist(b, employeeId);
            case EXIT_CLEARANCE_CHECKLIST -> exitClearance(b, employeeId, ov);
            case PERFORMANCE_APPRAISAL_SUMMARY -> appraisal(b, ov);
            case POLICY_ACKNOWLEDGEMENT -> policyAcknowledgement(b, employeeId, ov);
            case ASSET_HANDOVER_FORM -> assetHandover(b, employeeId, ov);
            case REIMBURSEMENT_CLAIM_FORM -> reimbursementForm(b, employeeId, ov);
            case HR_REQUEST_FORM -> hrRequestForm(b, employeeId, ov);
            case INTERVIEW_SCORECARD -> interviewScorecard(b, ov);
            case APPROVAL_MEMO -> approvalMemo(b, ov);
            default -> b.build();
        };
    }

    private DocumentSpec trainingCertificate(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov,
                                             String referenceNo) {
        CourseAssignment assignment = null;
        if (ov.containsKey("assignmentId")) {
            try {
                assignment = data.courseAssignments(null).stream()
                        .filter(a -> a.getId().equals(Long.parseLong(ov.get("assignmentId"))))
                        .findFirst().orElse(null);
            } catch (NumberFormatException ignored) {
            }
        }
        if (assignment == null) {
            assignment = data.courseAssignments(employeeId).stream()
                    .filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus()))
                    .findFirst()
                    .orElseGet(() -> data.courseAssignments(employeeId).stream().findFirst().orElse(null));
        }
        Course course = assignment == null ? null : data.course(assignment.getCourseId());
        String courseTitle = ov.getOrDefault("courseTitle",
                course == null ? ov.getOrDefault("course", "Mandatory HR Training") : course.getTitle());
        b.title("Certificate of Completion").subtitle("Training & Development · " + today()).showSignature(true);
        b.paragraph("This certifies that " + data.employeeVars(data.employee(employeeId).orElse(null)).get("employeeName")
                + " has successfully completed the training programme \"" + courseTitle + "\" conducted by "
                + data.orgName() + " on " + ov.getOrDefault("completionDate", today()) + ".");
        b.keyValues(Map.of(
                "Course", courseTitle,
                "Course Code", course == null ? ov.getOrDefault("courseCode", "—") : StudioDataResolver.orDash(course.getCode()),
                "Duration", course == null ? ov.getOrDefault("durationHours", "—") : course.getDurationHours() + " hours",
                "Mode", course == null ? "—" : StudioDataResolver.orDash(course.getMode()),
                "Status", assignment == null ? "COMPLETED" : StudioDataResolver.orDash(assignment.getStatus()),
                "Issued On", today()));
        b.callout("Certificate ID: " + ov.getOrDefault("certificateId", referenceNo));
        return b.build();
    }

    private DocumentSpec onboardingChecklist(DocumentSpec.Builder b, Long employeeId) {
        List<OnboardingTask> tasks = data.onboardingTasks(employeeId);
        List<List<String>> rows = new ArrayList<>();
        long completed = 0;
        for (OnboardingTask t : tasks) {
            if ("COMPLETED".equalsIgnoreCase(t.getStatus())) completed++;
            rows.add(List.of(StudioDataResolver.orDash(t.getTaskName()),
                    StudioDataResolver.orDash(t.getAssigneeRole()),
                    DateTimeUtil.formatDate(t.getDueDate()),
                    StudioDataResolver.orDash(t.getStatus()),
                    StudioDataResolver.orDash(t.getRemarks())));
        }
        b.title("Onboarding Checklist").subtitle("Induction Task Tracker · " + today());
        b.callout("Completion: " + completed + " of " + tasks.size() + " tasks");
        b.section(DocumentSection.withTable("Checklist", DocumentTable.of(
                List.of("Task", "Owner", "Due Date", "Status", "Remarks"), rows)));
        return b.build();
    }

    private DocumentSpec exitClearance(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        ExitRequest exit = data.latestExitRequest(employeeId);
        List<ClearanceTask> tasks = exit == null ? List.of() : data.clearanceTasks(exit.getId());
        List<List<String>> rows = new ArrayList<>();
        long cleared = 0;
        for (ClearanceTask t : tasks) {
            if ("CLEARED".equalsIgnoreCase(t.getStatus()) || "COMPLETED".equalsIgnoreCase(t.getStatus())) cleared++;
            rows.add(List.of(StudioDataResolver.orDash(t.getDepartmentName()),
                    StudioDataResolver.orDash(t.getTaskName()),
                    StudioDataResolver.orDash(t.getAssigneeRole()),
                    StudioDataResolver.orDash(t.getStatus()),
                    DateTimeUtil.formatDateTime(t.getClearedAt())));
        }
        b.title("Exit Clearance Checklist").subtitle("Separation Sign-Off · " + today());
        b.keyValues(Map.of(
                "Resignation Date", exit == null ? "—" : DateTimeUtil.formatDate(exit.getResignationDate()),
                "Last Working Day", exit == null ? ov.getOrDefault("lastWorkingDate", "—") : DateTimeUtil.formatDate(exit.getLastWorkingDate()),
                "Clearance Status", cleared + " / " + tasks.size() + " cleared"));
        b.section(DocumentSection.withTable("Departmental Clearance", DocumentTable.of(
                List.of("Department", "Task", "Assignee Role", "Status", "Cleared At"), rows)));
        return b.build();
    }

    private DocumentSpec appraisal(DocumentSpec.Builder b, Map<String, String> ov) {
        b.title("Performance Appraisal Summary").subtitle("Review Cycle: "
                + ov.getOrDefault("cycle", DateTimeUtil.fiscalYearLabel(null, 4)))
                .watermark("CONFIDENTIAL");
        b.keyValues(Map.of(
                "Appraisal Cycle", ov.getOrDefault("cycle", DateTimeUtil.fiscalYearLabel(null, 4)),
                "Overall Rating", ov.getOrDefault("rating", "To be discussed"),
                "Reviewer", ov.getOrDefault("reviewer", "Reporting Manager"),
                "Review Date", ov.getOrDefault("reviewDate", today()),
                "Recommendation", ov.getOrDefault("recommendation", "Development discussion")));
        b.paragraph("Key Achievements: " + ov.getOrDefault("achievements", "Documented in the appraisal portal."));
        b.paragraph("Development Areas: " + ov.getOrDefault("developmentAreas", "To be agreed with the reporting manager."));
        return b.build();
    }

    private DocumentSpec policyAcknowledgement(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        b.title("Policy Acknowledgement").subtitle("Employee Declaration · " + today());
        b.paragraph("I, " + data.employeeVars(data.employee(employeeId).orElse(null)).get("employeeName")
                + ", acknowledge that I have received, "
                + "read and understood " + ov.getOrDefault("policyName", "the Organisation HR Policies and Code of Conduct")
                + " (Version " + ov.getOrDefault("policyVersion", "1.0") + ") and agree to comply with its terms "
                + "throughout my employment.");
        b.keyValues(Map.of(
                "Policy", ov.getOrDefault("policyName", "HR Policies & Code of Conduct"),
                "Version", ov.getOrDefault("policyVersion", "1.0"),
                "Effective Date", ov.getOrDefault("effectiveDate", today()),
                "Acknowledged On", today()));
        return b.build();
    }

    private DocumentSpec assetHandover(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        b.title("Asset Handover Form").subtitle("IT & Corporate Property Record · " + today());
        List<List<String>> rows = new ArrayList<>();
        String assetName = ov.getOrDefault("assetName", "Laptop / corporate device");
        rows.add(List.of(ov.getOrDefault("assetCode", "To be recorded"), assetName,
                ov.getOrDefault("assetSerial", "—"),
                ov.getOrDefault("condition", "Good"),
                ov.getOrDefault("handoverType", "ISSUE"),
                today()));
        b.section(DocumentSection.withTable("Asset Details", DocumentTable.of(
                List.of("Asset Code", "Description", "Serial No.", "Condition", "Type", "Date"), rows)));
        b.keyValues(Map.of(
                "Employee", data.employeeVars(data.employee(employeeId).orElse(null)).get("employeeName"),
                "Issued By", ov.getOrDefault("issuedBy", "IT Asset Management"),
                "Received By", ov.getOrDefault("receivedBy", "Employee"),
                "Remarks", ov.getOrDefault("remarks", "—")));
        return b.build();
    }

    private DocumentSpec reimbursementForm(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        List<ExpenseClaim> claims = data.expenseClaims(employeeId);
        BigDecimal total = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (ExpenseClaim c : claims) {
            total = total.add(c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount());
            rows.add(List.of(StudioDataResolver.orDash(c.getClaimNumber()),
                    StudioDataResolver.orDash(c.getTitle()),
                    DateTimeUtil.formatDate(c.getClaimDate()),
                    StudioDataResolver.orDash(c.getStatus()),
                    StudioDataResolver.money(c.getTotalAmount())));
        }
        b.title("Reimbursement Claim Form").subtitle("Expense Statement · " + today()).watermark("CONFIDENTIAL");
        b.keyValues(Map.of("Claims on Record", String.valueOf(claims.size()),
                "Total Claimed", StudioDataResolver.money(total),
                "Payment Mode", ov.getOrDefault("paymentMode", "Bank Transfer")));
        b.section(DocumentSection.withTable("Claim Summary", DocumentTable.of(
                List.of("Claim No.", "Title", "Claim Date", "Status", "Amount (INR)"), rows)
                .withTotals(List.of("TOTAL", claims.size() + " claims", "—", "—", StudioDataResolver.money(total)))));
        return b.build();
    }

    private DocumentSpec hrRequestForm(DocumentSpec.Builder b, Long employeeId, Map<String, String> ov) {
        List<HRRequest> requests = data.hrRequests(employeeId);
        List<List<String>> rows = new ArrayList<>();
        for (HRRequest r : requests) {
            rows.add(List.of(StudioDataResolver.orDash(r.getSubject()),
                    StudioDataResolver.orDash(r.getStatus()),
                    StudioDataResolver.orDash(r.getPriority()),
                    DateTimeUtil.formatDate(r.getDueDate()),
                    StudioDataResolver.orDash(r.getResolutionNotes())));
        }
        b.title("HR Service Request Form").subtitle("Request Ledger · " + today());
        b.keyValues(Map.of("Requests on Record", String.valueOf(requests.size()),
                "Request Subject", ov.getOrDefault("subject", "As per selected records")));
        b.section(DocumentSection.withTable("HR Requests", DocumentTable.of(
                List.of("Subject", "Status", "Priority", "Due Date", "Resolution"), rows)));
        return b.build();
    }

    private DocumentSpec interviewScorecard(DocumentSpec.Builder b, Map<String, String> ov) {
        b.title("Interview Scorecard").subtitle("Candidate Evaluation Record · " + today()).watermark("CONFIDENTIAL");
        b.keyValues(Map.of(
                "Candidate Name", ov.getOrDefault("candidateName", "—"),
                "Position", ov.getOrDefault("position", "—"),
                "Interview Date", ov.getOrDefault("interviewDate", today()),
                "Interviewer", ov.getOrDefault("interviewer", "—"),
                "Overall Recommendation", ov.getOrDefault("recommendation", "Pending")));
        List<List<String>> rows = List.of(
                List.of("Technical Competence", ov.getOrDefault("technicalScore", "—"), ov.getOrDefault("technicalNotes", "—")),
                List.of("Communication", ov.getOrDefault("communicationScore", "—"), ov.getOrDefault("communicationNotes", "—")),
                List.of("Culture & Values", ov.getOrDefault("cultureScore", "—"), ov.getOrDefault("cultureNotes", "—")));
        b.section(DocumentSection.withTable("Evaluation Criteria", DocumentTable.of(
                List.of("Criterion", "Rating", "Notes"), rows)));
        return b.build();
    }

    private DocumentSpec approvalMemo(DocumentSpec.Builder b, Map<String, String> ov) {
        b.title("Approval Memo").subtitle("Internal Decision Record · " + today());
        b.paragraph("Subject: " + ov.getOrDefault("subject", "HR Policy / Process Approval"));
        b.paragraph(ov.getOrDefault("body", "The undersigned records the approval decision for the subject matter "
                + "and authorises the Human Resources Department to proceed with implementation."));
        b.keyValues(Map.of(
                "Requested By", ov.getOrDefault("requestedBy", "Human Resources Department"),
                "Approved By", ov.getOrDefault("approvedBy", "Authorized Approver"),
                "Decision", ov.getOrDefault("decision", "APPROVED"),
                "Effective Date", ov.getOrDefault("effectiveDate", today())));
        return b.build();
    }
}
