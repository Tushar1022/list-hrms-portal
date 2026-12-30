package com.hrms.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Common enterprise format validators (Indian statutory IDs, contact details, password strength).
 */
public final class ValidationUtil {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern INDIAN_MOBILE = Pattern.compile("^(?:\\+91[-\\s]?)?[6-9]\\d{9}$");
    private static final Pattern PAN = Pattern.compile("^[A-Z]{5}\\d{4}[A-Z]$");
    private static final Pattern AADHAAR = Pattern.compile("^\\d{12}$");
    private static final Pattern IFSC = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");
    private static final Pattern EMP_CODE = Pattern.compile("^[A-Z0-9\\-_]{3,30}$");

    private ValidationUtil() {
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL.matcher(email.trim()).matches();
    }

    public static boolean isValidIndianMobile(String phone) {
        return phone != null && INDIAN_MOBILE.matcher(phone.trim()).matches();
    }

    public static boolean isValidPan(String pan) {
        return pan != null && PAN.matcher(pan.trim().toUpperCase()).matches();
    }

    public static boolean isValidAadhaar(String aadhaar) {
        return aadhaar != null && AADHAAR.matcher(aadhaar.replaceAll("\\s+", "")).matches();
    }

    public static boolean isValidIfsc(String ifsc) {
        return ifsc != null && IFSC.matcher(ifsc.trim().toUpperCase()).matches();
    }

    public static boolean isValidEmployeeCode(String code) {
        return code != null && EMP_CODE.matcher(code.trim().toUpperCase()).matches();
    }

    public record PasswordEvaluation(int score, boolean strong, List<String> issues) {
    }

    public static PasswordEvaluation evaluatePassword(String password) {
        List<String> issues = new ArrayList<>();
        int score = 0;
        if (password == null || password.length() < 8) issues.add("At least 8 characters");
        else score++;
        if (password == null || !password.matches(".*[A-Z].*")) issues.add("One uppercase letter");
        else score++;
        if (password == null || !password.matches(".*[a-z].*")) issues.add("One lowercase letter");
        else score++;
        if (password == null || !password.matches(".*\\d.*")) issues.add("One digit");
        else score++;
        if (password == null || !password.matches(".*[^A-Za-z0-9].*")) issues.add("One special character");
        else score++;
        return new PasswordEvaluation(score, issues.isEmpty(), issues);
    }
}
