package com.hrms.util;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/**
 * Date/time utilities tailored for HR operations (business days, tenure, fiscal years, age).
 */
public final class DateTimeUtil {

    public static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    public static final DateTimeFormatter DISPLAY_DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    public static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy");
    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");

    private DateTimeUtil() {
    }

    public static long countBusinessDays(LocalDate start, LocalDate end, Collection<LocalDate> holidays) {
        if (start == null || end == null || end.isBefore(start)) return 0;
        Set<LocalDate> holidaySet = holidays == null ? Collections.emptySet() : Set.copyOf(holidays);
        long days = 0;
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            DayOfWeek dow = cursor.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidaySet.contains(cursor)) {
                days++;
            }
            cursor = cursor.plusDays(1);
        }
        return days;
    }

    public static int calculateAge(LocalDate birthDate) {
        if (birthDate == null) return 0;
        return Math.max(0, Period.between(birthDate, LocalDate.now()).getYears());
    }

    public static String formatTenure(LocalDate joiningDate, LocalDate asOf) {
        if (joiningDate == null) return "—";
        LocalDate end = asOf != null ? asOf : LocalDate.now();
        if (end.isBefore(joiningDate)) return "Not started";
        Period p = Period.between(joiningDate, end);
        if (p.getYears() == 0 && p.getMonths() == 0) {
            return p.getDays() + (p.getDays() == 1 ? " day" : " days");
        }
        StringBuilder sb = new StringBuilder();
        if (p.getYears() > 0) sb.append(p.getYears()).append(p.getYears() == 1 ? " yr" : " yrs");
        if (p.getMonths() > 0) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(p.getMonths()).append(p.getMonths() == 1 ? " mo" : " mos");
        }
        return sb.toString();
    }

    public static String fiscalYearLabel(LocalDate date, int startMonth) {
        LocalDate ref = date != null ? date : LocalDate.now();
        int m = (startMonth >= 1 && startMonth <= 12) ? startMonth : 4;
        int startYear = ref.getMonthValue() >= m ? ref.getYear() : ref.getYear() - 1;
        return String.format("FY %d-%02d", startYear, (startYear + 1) % 100);
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "—" : date.format(DISPLAY_DATE);
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt == null ? "—" : dt.format(DISPLAY_DATE_TIME);
    }

    public static String formatMonthYear(int year, int month) {
        if (month < 1 || month > 12) return month + "/" + year;
        return YearMonth.of(year, month).format(MONTH_YEAR);
    }

    public static long daysUntil(LocalDate target) {
        return target == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(LocalDate.now(), target);
    }

    public static boolean isBetweenInclusive(LocalDate target, LocalDate start, LocalDate end) {
        if (target == null || start == null || end == null) return false;
        return !target.isBefore(start) && !target.isAfter(end);
    }
}
