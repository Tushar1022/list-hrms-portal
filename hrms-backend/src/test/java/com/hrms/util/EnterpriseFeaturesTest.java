package com.hrms.util;

import com.hrms.logging.ApiExecutionContext;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseFeaturesTest {

    @Test
    void numberToWordsFormatsIndianRupees() {
        assertEquals("Rupees One Lakh Twenty Five Thousand Four Hundred Fifty and Fifty Paise Only",
                NumberToWordsUtil.toIndianRupees(new BigDecimal("125450.50")));
        assertEquals("Rupees Zero Only", NumberToWordsUtil.toIndianRupees(BigDecimal.ZERO));
    }

    @Test
    void dateTimeUtilCountsBusinessDaysAndTenure() {
        long days = DateTimeUtil.countBusinessDays(
                LocalDate.of(2026, 12, 21), // Mon
                LocalDate.of(2026, 12, 27), // Sun
                List.of(LocalDate.of(2026, 12, 25))
        );
        assertEquals(4, days);
        assertEquals("FY 2026-27", DateTimeUtil.fiscalYearLabel(LocalDate.of(2026, 12, 29), 4));
        assertEquals("2 yrs 3 mos", DateTimeUtil.formatTenure(LocalDate.of(2024, 9, 1), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void maskingAndValidationUtilitiesWork() {
        assertEquals("AB******4F", MaskingUtil.maskPan("ABCDE1234F"));
        assertTrue(ValidationUtil.isValidPan("ABCDE1234F"));
        assertTrue(ValidationUtil.isValidIfsc("HDFC0001234"));
        assertTrue(ValidationUtil.evaluatePassword("Strong@123").strong());
        assertFalse(ValidationUtil.evaluatePassword("weak").strong());
    }

    @Test
    void zipAndMagicBytesAndExecutionContextWork() {
        byte[] pdfHeader = "%PDF-1.4\n".getBytes();
        assertTrue(FileValidationUtil.matchesMagicBytes("pdf", pdfHeader));
        byte[] zip = ZipArchiveUtil.createZip(Map.of("../evil/a.pdf", pdfHeader, "a.pdf", pdfHeader));
        assertTrue(zip.length > 0);
        assertTrue(FileValidationUtil.matchesMagicBytes("zip", zip));

        ApiExecutionContext.start("req123", "GET", "http://localhost:8080/api/employees", "127.0.0.1");
        ApiExecutionContext.setHandler("EmployeeController", "list");
        ApiExecutionContext.recordQuery("select * from employees");
        assertEquals("EmployeeController#list", ApiExecutionContext.get().getHandlerSignature());
        assertEquals(1, ApiExecutionContext.get().getQueryCount());
        ApiExecutionContext.clear();
        assertNull(ApiExecutionContext.get());
    }
}
