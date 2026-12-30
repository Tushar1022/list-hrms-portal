package com.hrms.studio;

import com.hrms.employee.Employee;
import com.hrms.util.DateTimeUtil;
import com.hrms.util.StringFormatUtil;

import java.util.LinkedHashMap;
import java.util.Map;

public interface DocumentBuilder {

    boolean supports(DocumentType type);

    DocumentSpec build(DocumentType type, Long employeeId, Map<String, String> overrides,
                       String referenceNo, String verificationToken);

    default DocumentSpec.Builder base(DocumentType type, Long employeeId, Map<String, String> overrides,
                                      String referenceNo, String verificationToken, StudioDataResolver data) {
        Employee emp = data.employee(employeeId).orElse(null);
        Map<String, String> safeOverrides = overrides == null ? Map.of() : overrides;
        StudioDocumentTemplate template = data.activeTemplate(type);
        Map<String, String> vars = data.employeeVars(emp);
        vars.putAll(safeOverrides);
        vars.put("referenceNo", referenceNo);

        String dept = emp == null ? safeOverrides.getOrDefault("department", "—") : data.deptName(emp.getDepartmentId());
        String desig = emp == null ? safeOverrides.getOrDefault("designation", "—") : data.desigName(emp.getDesignationId());
        String loc = emp == null ? safeOverrides.getOrDefault("location", "—") : data.locName(emp.getLocationId());
        String recipientName = safeOverrides.getOrDefault("employeeName",
                emp == null ? safeOverrides.getOrDefault("recipientName", "Valued Employee") : emp.getFullName());
        String recipientLines = String.format("Employee Code: %s%nDepartment: %s%nDesignation: %s%nLocation: %s",
                emp == null ? safeOverrides.getOrDefault("employeeCode", "—") : StudioDataResolver.orDash(emp.getEmployeeCode()),
                dept, desig, loc);

        DocumentSpec.Builder builder = DocumentSpec.builder(type)
                .referenceNo(referenceNo)
                .verificationToken(verificationToken)
                .organizationName(data.orgName())
                .organizationTagline("Human Resources & Administration")
                .organizationAddress(data.orgAddress())
                .recipientName(recipientName)
                .recipientLines(recipientLines)
                .watermark(type.sensitive() ? "CONFIDENTIAL" : "ORIGINAL")
                .accentColor(template != null && template.getAccentColor() != null ? template.getAccentColor() : "#D97706")
                .showLetterhead(template == null || template.isShowLetterhead())
                .showQrVerification(template == null || template.isShowQrVerification())
                .showSignature(template == null || template.isShowSignature())
                .metadata("employeeId", employeeId == null ? "" : String.valueOf(employeeId))
                .metadata("employeeCode", vars.get("employeeCode"))
                .metadata("department", dept)
                .metadata("designation", desig)
                .metadata("location", loc)
                .metadata("templateCode", template == null ? "" : template.getCode())
                .metadata("templateVersion", template == null ? "" : String.valueOf(template.getVersion()));

        if (safeOverrides.containsKey("title")) builder.title(safeOverrides.get("title"));
        if (safeOverrides.containsKey("subtitle")) builder.subtitle(safeOverrides.get("subtitle"));
        if (safeOverrides.containsKey("watermark")) builder.watermark(safeOverrides.get("watermark"));
        if (safeOverrides.containsKey("accentColor")) builder.accentColor(safeOverrides.get("accentColor"));
        if (safeOverrides.containsKey("showLetterhead")) builder.showLetterhead(Boolean.parseBoolean(safeOverrides.get("showLetterhead")));
        if (safeOverrides.containsKey("showQrVerification")) builder.showQrVerification(Boolean.parseBoolean(safeOverrides.get("showQrVerification")));
        if (safeOverrides.containsKey("showSignature")) builder.showSignature(Boolean.parseBoolean(safeOverrides.get("showSignature")));
        if (safeOverrides.containsKey("signatory")) builder.signatureLabels(safeOverrides.get("signatory"), null);
        if (safeOverrides.containsKey("recipient")) builder.recipientLines(safeOverrides.get("recipient"));

        String body = data.interpolatedBody(type, emp, safeOverrides);
        if (body != null && !body.isBlank()) {
            for (String paragraph : body.split("\\r?\\n\\r?\\n")) {
                if (!paragraph.isBlank()) builder.paragraph(paragraph.trim());
            }
        }
        if (safeOverrides.containsKey("body") && !safeOverrides.get("body").isBlank()) {
            for (String paragraph : safeOverrides.get("body").split("\\r?\\n\\r?\\n")) {
                if (!paragraph.isBlank()) builder.paragraph(paragraph.trim());
            }
        }
        if (template != null && template.getFooterText() != null && !template.getFooterText().isBlank()) {
            builder.metadata("templateFooter", StringFormatUtil.interpolate(template.getFooterText(), vars));
        }
        return builder;
    }

    default Map<String, String> contextVars(StudioDataResolver data, Long employeeId, Map<String, String> overrides) {
        Map<String, String> vars = new LinkedHashMap<>(data.employeeVars(data.employee(employeeId).orElse(null)));
        if (overrides != null) vars.putAll(overrides);
        return vars;
    }

    default String today() {
        return DateTimeUtil.formatDate(java.time.LocalDate.now());
    }
}
