package com.hrms.studio;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record DocumentTable(
        List<String> headers,
        List<List<String>> rows,
        List<String> totals,
        Set<Integer> numericColumns,
        boolean landscape
) {

    public static DocumentTable of(List<String> headers, List<List<String>> rows) {
        return new DocumentTable(headers, rows, null, detectNumericColumns(headers), false);
    }

    public static DocumentTable wide(List<String> headers, List<List<String>> rows) {
        return new DocumentTable(headers, rows, null, detectNumericColumns(headers), true);
    }

    public DocumentTable withTotals(List<String> totals) {
        return new DocumentTable(headers, rows, totals, numericColumns, landscape);
    }

    public boolean hasTotals() {
        return totals != null && !totals.isEmpty();
    }

    public boolean isEmpty() {
        return headers == null || headers.isEmpty();
    }

    private static Set<Integer> detectNumericColumns(List<String> headers) {
        if (headers == null) return Set.of();
        java.util.Set<Integer> numeric = new java.util.LinkedHashSet<>();
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).toLowerCase(java.util.Locale.ROOT);
            if (h.matches(".*(amount|net|gross|deduction|earnings|salary|balance|total|cost|claim|inr|rs|paid|days|hours|count|entitlement|used|tax).*")) {
                numeric.add(i);
            }
        }
        return Set.copyOf(numeric);
    }

    public int alignment(int column) {
        return numericColumns != null && numericColumns.contains(column)
                ? com.lowagie.text.Element.ALIGN_RIGHT
                : com.lowagie.text.Element.ALIGN_LEFT;
    }

    public List<List<String>> safeRows() {
        return rows == null ? List.of() : rows;
    }

    public Map<String, String> asCsvRow(int rowIndex) {
        Map<String, String> map = new java.util.LinkedHashMap<>();
        List<String> row = safeRows().get(rowIndex);
        for (int i = 0; i < headers.size(); i++) {
            map.put(headers.get(i), i < row.size() && row.get(i) != null ? row.get(i) : "");
        }
        return map;
    }
}
