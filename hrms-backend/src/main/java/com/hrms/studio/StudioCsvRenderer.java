package com.hrms.studio;

import com.hrms.util.StringFormatUtil;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class StudioCsvRenderer {

    private StudioCsvRenderer() {
    }

    public static byte[] render(DocumentSpec spec) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Document", spec.documentType().label()));
        rows.add(List.of("Reference No", StudioDataResolver.orDash(spec.referenceNo())));
        rows.add(List.of("Category", spec.category() == null ? "—" : spec.category().name()));
        rows.add(List.of("Organization", StudioDataResolver.orDash(spec.organizationName())));
        rows.add(List.of("Issued Date", String.valueOf(spec.issueDate())));
        rows.add(List.of("Verification Token", StudioDataResolver.orDash(spec.verificationToken())));
        rows.add(List.of("SHA-256", StudioDataResolver.orDash(spec.checksumSnippet())));
        rows.add(List.of());

        if (spec.recipientName() != null && !spec.recipientName().isBlank()) {
            rows.add(List.of("Recipient", spec.recipientName()));
        }
        if (spec.keyValues() != null) {
            for (Map.Entry<String, String> entry : spec.keyValues().entrySet()) {
                rows.add(List.of(entry.getKey(), StudioDataResolver.orDash(entry.getValue())));
            }
        }
        rows.add(List.of());
        if (spec.paragraphs() != null) {
            for (String paragraph : spec.paragraphs()) {
                rows.add(List.of(paragraph));
            }
        }
        for (DocumentSection section : spec.sections()) {
            if (section == null) continue;
            if (section.heading() != null && !section.heading().isBlank()) rows.add(List.of(section.heading()));
            if (section.paragraphs() != null) {
                for (String paragraph : section.paragraphs()) {
                    if (paragraph != null && !paragraph.isBlank()) rows.add(List.of(paragraph));
                }
            }
            if (section.keyValues() != null) {
                for (Map.Entry<String, String> e : section.keyValues().entrySet()) {
                    rows.add(List.of(e.getKey(), StudioDataResolver.orDash(e.getValue())));
                }
            }
            if (section.callout() != null && !section.callout().isBlank()) rows.add(List.of(section.callout()));
            if (section.table() != null && !section.table().isEmpty()) appendTable(rows, section.table());
        }
        if (spec.hasTable()) appendTable(rows, spec.table());
        if (spec.callout() != null && !spec.callout().isBlank()) rows.add(List.of(spec.callout()));
        rows.add(List.of());
        rows.add(List.of("System-generated document · Verify authenticity with HRMS-VERIFY:"
                + StringFormatUtil.nullToEmpty(spec.verificationToken())));

        int maxCols = 1;
        for (List<String> row : rows) maxCols = Math.max(maxCols, row.size());
        StringBuilder sb = new StringBuilder();
        for (List<String> row : rows) {
            for (int i = 0; i < maxCols; i++) {
                if (i > 0) sb.append(',');
                sb.append(escape(i < row.size() ? row.get(i) : ""));
            }
            sb.append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendTable(List<List<String>> rows, DocumentTable table) {
        if (table.headers() != null && !table.headers().isEmpty()) {
            rows.add(new ArrayList<>(table.headers()));
        }
        for (List<String> row : table.safeRows()) {
            rows.add(new ArrayList<>(row));
        }
        if (table.hasTotals()) rows.add(new ArrayList<>(table.totals()));
        rows.add(List.of());
    }

    private static String escape(String value) {
        String safe = StringFormatUtil.neutralizeCsv(value == null ? "" : value);
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
