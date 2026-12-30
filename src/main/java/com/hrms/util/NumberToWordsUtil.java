package com.hrms.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converts monetary amounts into Indian numbering words (Crore / Lakh / Thousand)
 * for payslips, final settlements, and official letters.
 */
public final class NumberToWordsUtil {

    private static final String[] UNITS = {
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
    };

    private static final String[] TENS = {
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    };

    private NumberToWordsUtil() {
    }

    public static String toIndianRupees(BigDecimal amount) {
        if (amount == null) return "Rupees Zero Only";
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        boolean negative = rounded.signum() < 0;
        rounded = rounded.abs();

        long rupees = rounded.longValue();
        int paise = rounded.remainder(BigDecimal.ONE).movePointRight(2).intValue();

        StringBuilder sb = new StringBuilder();
        if (negative) sb.append("Minus ");
        sb.append("Rupees ").append(rupees == 0 ? "Zero" : convertNumber(rupees));
        if (paise > 0) {
            sb.append(" and ").append(convertNumber(paise)).append(" Paise");
        }
        sb.append(" Only");
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    public static String convertNumber(long number) {
        if (number == 0) return "Zero";
        StringBuilder words = new StringBuilder();
        if (number >= 10_000_000L) {
            words.append(convertNumber(number / 10_000_000L)).append(" Crore ");
            number %= 10_000_000L;
        }
        if (number >= 100_000L) {
            words.append(convertBelowThousand((int) (number / 100_000L))).append(" Lakh ");
            number %= 100_000L;
        }
        if (number >= 1_000L) {
            words.append(convertBelowThousand((int) (number / 1_000L))).append(" Thousand ");
            number %= 1_000L;
        }
        if (number > 0) {
            words.append(convertBelowThousand((int) number));
        }
        return words.toString().trim();
    }

    private static String convertBelowThousand(int n) {
        StringBuilder sb = new StringBuilder();
        if (n >= 100) {
            sb.append(UNITS[n / 100]).append(" Hundred");
            n %= 100;
            if (n > 0) sb.append(' ');
        }
        if (n >= 20) {
            sb.append(TENS[n / 10]);
            if (n % 10 > 0) sb.append(' ').append(UNITS[n % 10]);
        } else if (n > 0) {
            sb.append(UNITS[n]);
        }
        return sb.toString();
    }
}
