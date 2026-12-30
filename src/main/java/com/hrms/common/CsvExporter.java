package com.hrms.common;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class CsvExporter {

    private CsvExporter() {
    }

    @SafeVarargs
    public static ResponseEntity<byte[]> csv(String filename, List<?> rows,
                                             Map.Entry<String, Function<Object, Object>>... columns) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", escapeHeader(columns))).append("\n");
        for (Object row : rows) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < columns.length; i++) {
                if (i > 0) line.append(',');
                Object value = columns[i].getValue().apply(row);
                line.append(escape(value == null ? "" : String.valueOf(value)));
            }
            sb.append(line).append('\n');
        }
        String safeName = (filename == null ? "export.csv" : filename)
                .replaceAll("[\\r\\n\"\\\\/]+", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    @SafeVarargs
    private static List<String> escapeHeader(Map.Entry<String, Function<Object, Object>>... columns) {
        return java.util.Arrays.stream(columns).map(c -> escape(c.getKey())).toList();
    }

    /** Neutralizes spreadsheet formula injection (OWASP CSV Injection) and escapes RFC 4180 quotes. */
    private static String escape(String value) {
        String neutralized = value;
        if (!neutralized.isEmpty()) {
            char first = neutralized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                neutralized = "'" + neutralized;
            }
        }
        String safe = neutralized.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }
}
