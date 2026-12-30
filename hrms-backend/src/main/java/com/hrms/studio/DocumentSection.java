package com.hrms.studio;

import java.util.List;
import java.util.Map;

public record DocumentSection(
        String heading,
        List<String> paragraphs,
        Map<String, String> keyValues,
        DocumentTable table,
        String callout
) {

    public static DocumentSection of(String heading, Map<String, String> keyValues) {
        return new DocumentSection(heading, List.of(), keyValues, null, null);
    }

    public static DocumentSection prose(String heading, List<String> paragraphs) {
        return new DocumentSection(heading, paragraphs, Map.of(), null, null);
    }

    public static DocumentSection withTable(String heading, DocumentTable table) {
        return new DocumentSection(heading, List.of(), Map.of(), table, null);
    }

    public static DocumentSection callout(String heading, String callout) {
        return new DocumentSection(heading, List.of(), Map.of(), null, callout);
    }
}
