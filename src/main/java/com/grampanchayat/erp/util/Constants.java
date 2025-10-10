package com.grampanchayat.erp.util;

public class Constants {

    // JWT Constants
    public static final long JWT_EXPIRATION = 86400000; // 24 hours

    // OTP Constants
    public static final int OTP_LENGTH = 6;
    public static final int OTP_EXPIRY_MINUTES = 10;
    public static final int MAX_OTP_ATTEMPTS_PER_HOUR = 5;

    // File Upload Constants
    public static final long MAX_FILE_SIZE = 5242880; // 5MB
    public static final String[] ALLOWED_FILE_TYPES = {"image/jpeg", "image/png", "application/pdf"};

    // Payment Constants
    public static final String CURRENCY_INR = "INR";
    public static final String PAYMENT_METHOD_RAZORPAY = "RAZORPAY";

    // Role Constants
    public static final String ROLE_RESIDENT = "ROLE_RESIDENT";
    public static final String ROLE_OFFICIAL = "ROLE_OFFICIAL";
    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    // Complaint Constants
    public static final int COMPLAINT_SLA_DAYS = 7;

    // Bill Constants
    public static final int BILL_DUE_DAYS = 30;

    private Constants() {
        // Utility class
    }
}