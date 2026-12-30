package com.hrms.util;

/**
 * Masks sensitive PII fields (PAN, Aadhaar, bank account, email, phone) for logs, APIs, and PDFs.
 */
public final class MaskingUtil {

    private MaskingUtil() {
    }

    public static String maskTail(String value, int visibleEnd) {
        if (value == null || value.isBlank()) return "";
        String clean = value.trim();
        if (clean.length() <= visibleEnd) return "*".repeat(clean.length());
        return "*".repeat(clean.length() - visibleEnd) + clean.substring(clean.length() - visibleEnd);
    }

    public static String maskPan(String pan) {
        if (pan == null || pan.isBlank()) return "";
        String clean = pan.trim().toUpperCase();
        if (clean.length() < 6) return maskTail(clean, 2);
        return clean.substring(0, 2) + "*".repeat(clean.length() - 4) + clean.substring(clean.length() - 2);
    }

    public static String maskAadhaar(String aadhaar) {
        if (aadhaar == null || aadhaar.isBlank()) return "";
        String digits = aadhaar.replaceAll("\\s+", "");
        return maskTail(digits, 4);
    }

    public static String maskBankAccount(String account) {
        return maskTail(account, 4);
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return maskTail(email, 3);
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 2) return local.charAt(0) + "***" + domain;
        return local.substring(0, 2) + "***" + domain;
    }

    public static String maskPhone(String phone) {
        return maskTail(phone, 4);
    }
}
