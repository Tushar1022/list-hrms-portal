package com.hrms.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Safe text formatting, slug generation, initials, truncation, and template interpolation.
 */
public final class StringFormatUtil {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");

    private StringFormatUtil() {
    }

    public static String nullToEmpty(String v) {
        return v == null ? "" : v;
    }

    public static String safeTruncate(String value, int maxLen) {
        if (value == null) return null;
        if (value.length() <= maxLen) return value;
        return maxLen <= 3 ? value.substring(0, Math.max(0, maxLen)) : value.substring(0, maxLen - 3) + "...";
    }

    public static String sanitizeFilename(String filename, String fallback) {
        String base = (filename == null || filename.isBlank()) ? fallback : filename;
        return base.replaceAll("[\\r\\n\"\\\\/:*?<>|]+", "_").trim();
    }

    public static String slugify(String input) {
        if (input == null) return "";
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    public static String titleCase(String input) {
        if (input == null || input.isBlank()) return "";
        String[] parts = input.trim().toLowerCase(Locale.ROOT).split("[\\s_]+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    public static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "U";
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty() && sb.length() < 2) sb.append(Character.toUpperCase(p.charAt(0)));
        }
        return sb.isEmpty() ? "U" : sb.toString();
    }

    public static String interpolate(String template, Map<String, String> values) {
        if (template == null) return "";
        if (values == null || values.isEmpty()) return template;
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String val = values.getOrDefault(key, "");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(val == null ? "" : val));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public static String neutralizeCsv(String value) {
        if (value == null || value.isEmpty()) return "";
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
