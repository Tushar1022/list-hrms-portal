package com.hrms.studio;

import com.hrms.util.StringFormatUtil;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.DefaultIndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class StudioXlsxRenderer {

    private StudioXlsxRenderer() {
    }

    public static byte[] render(DocumentSpec spec) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(safeSheetName(spec.documentType().label()));
            Font titleFont = font(wb, 16, true, 0xFFFFFF);
            Font headerFont = font(wb, 10, true, 0xFFFFFF);
            Font labelFont = font(wb, 10, true, 0x0B2545);
            Font bodyFont = font(wb, 10, false, 0x1E293B);
            Font smallFont = font(wb, 9, false, 0x64748B);
            Font totalFont = font(wb, 10, true, 0xFFFFFF);

            CellStyle titleStyle = style(wb, titleFont, 0x0B2545, false);
            CellStyle headerStyle = style(wb, headerFont, 0x16406F, true);
            CellStyle labelStyle = style(wb, labelFont, 0xF8FAFC, true);
            CellStyle bodyStyle = style(wb, bodyFont, null, false);
            CellStyle zebraStyle = style(wb, bodyFont, 0xF8FAFC, false);
            CellStyle calloutStyle = style(wb, labelFont, 0xECFDF5, true);
            CellStyle totalStyle = style(wb, totalFont, 0x0B2545, true);
            CellStyle smallStyle = style(wb, smallFont, null, false);
            DataFormat moneyFormat = wb.createDataFormat();
            CellStyle moneyStyle = wb.createCellStyle();
            moneyStyle.cloneStyleFrom(bodyStyle);
            moneyStyle.setDataFormat(moneyFormat.getFormat("#,##0.00"));
            CellStyle zebraMoneyStyle = wb.createCellStyle();
            zebraMoneyStyle.cloneStyleFrom(zebraStyle);
            zebraMoneyStyle.setDataFormat(moneyFormat.getFormat("#,##0.00"));

            List<Integer> widths = new ArrayList<>();
            int row = 0;
            Row titleRow = sheet.createRow(row++);
            titleRow.setHeightInPoints(32);
            cell(titleRow, 0, spec.title() + "  |  " + spec.organizationName(), titleStyle, widths);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 5));

            row = metaRow(sheet, row, "Document Type", spec.documentType().label(), "Reference No", spec.referenceNo(), labelStyle, bodyStyle, widths);
            row = metaRow(sheet, row, "Category", spec.category() == null ? "—" : spec.category().name(),
                    "Issued Date", String.valueOf(spec.issueDate()), labelStyle, bodyStyle, widths);
            row = metaRow(sheet, row, "Verification Token", spec.verificationToken(),
                    "SHA-256", spec.checksumSnippet(), labelStyle, bodyStyle, widths);
            row++;

            if (spec.recipientName() != null && !spec.recipientName().isBlank()) {
                Row recipient = sheet.createRow(row++);
                cell(recipient, 0, "Recipient", labelStyle, widths);
                cell(recipient, 1, spec.recipientName(), bodyStyle, widths);
            }
            if (spec.keyValues() != null) {
                for (Map.Entry<String, String> e : spec.keyValues().entrySet()) {
                    Row kv = sheet.createRow(row++);
                    cell(kv, 0, e.getKey(), labelStyle, widths);
                    cell(kv, 1, StudioDataResolver.orDash(e.getValue()), bodyStyle, widths);
                }
            }
            if (spec.paragraphs() != null) {
                for (String p : spec.paragraphs()) {
                    if (p == null || p.isBlank()) continue;
                    Row pr = sheet.createRow(row++);
                    cell(pr, 0, p.trim(), bodyStyle, widths);
                }
            }
            row++;

            if (spec.hasTable()) {
                row = sectionHeading(sheet, row, "Record Details", labelStyle, widths);
                row = writeTable(sheet, row, spec.table(), headerStyle, bodyStyle, zebraStyle,
                        moneyStyle, zebraMoneyStyle, totalStyle, widths);
            }
            for (DocumentSection section : spec.sections()) {
                if (section == null) continue;
                if (section.heading() != null && !section.heading().isBlank()) {
                    row = sectionHeading(sheet, row, section.heading(), labelStyle, widths);
                }
                if (section.paragraphs() != null) {
                    for (String p : section.paragraphs()) {
                        if (p != null && !p.isBlank()) row = cellRow(sheet, row, p.trim(), bodyStyle, widths);
                    }
                }
                if (section.keyValues() != null) {
                    for (Map.Entry<String, String> e : section.keyValues().entrySet()) {
                        Row kv = sheet.createRow(row++);
                        cell(kv, 0, e.getKey(), labelStyle, widths);
                        cell(kv, 1, StudioDataResolver.orDash(e.getValue()), bodyStyle, widths);
                    }
                }
                if (section.table() != null && !section.table().isEmpty()) {
                    row = writeTable(sheet, row, section.table(), headerStyle, bodyStyle, zebraStyle,
                            moneyStyle, zebraMoneyStyle, totalStyle, widths);
                }
                if (section.callout() != null && !section.callout().isBlank()) {
                    row = cellRow(sheet, row, section.callout(), calloutStyle, widths);
                }
            }
            if (spec.callout() != null && !spec.callout().isBlank()) {
                row = cellRow(sheet, row, spec.callout(), calloutStyle, widths);
            }
            row++;
            row = cellRow(sheet, row, "System-generated document · Verify authenticity via HRMS-VERIFY:"
                    + StringFormatUtil.nullToEmpty(spec.verificationToken()), smallStyle, widths);
            cellRow(sheet, row, "SHA-256: " + StringFormatUtil.nullToEmpty(spec.checksumSnippet()), smallStyle, widths);

            for (int c = 0; c < Math.min(8, widths.size()); c++) {
                sheet.setColumnWidth(c, Math.min(70, Math.max(14, widths.get(c) + 3)) * 256);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to render XLSX document: " + ex.getMessage(), ex);
        }
    }

    private static int writeTable(Sheet sheet, int row, DocumentTable table,
                                  CellStyle headerStyle, CellStyle bodyStyle, CellStyle zebraStyle,
                                  CellStyle moneyStyle, CellStyle zebraMoneyStyle, CellStyle totalStyle,
                                  List<Integer> widths) {
        Row header = sheet.createRow(row++);
        for (int c = 0; c < table.headers().size(); c++) {
            cell(header, c, table.headers().get(c), headerStyle, widths);
        }
        int index = 0;
        for (List<String> dataRow : table.safeRows()) {
            boolean striped = index++ % 2 == 1;
            Row r = sheet.createRow(row++);
            for (int c = 0; c < table.headers().size(); c++) {
                String value = c < dataRow.size() ? dataRow.get(c) : "—";
                boolean numeric = table.numericColumns() != null && table.numericColumns().contains(c);
                Cell cell = r.createCell(c);
                trackWidth(widths, c, value);
                BigDecimal parsed = numeric ? parseNumber(value) : null;
                if (parsed != null) {
                    cell.setCellValue(parsed.doubleValue());
                    cell.setCellStyle(striped ? zebraMoneyStyle : moneyStyle);
                } else {
                    cell.setCellValue(StudioDataResolver.orDash(value));
                    cell.setCellStyle(striped ? zebraStyle : bodyStyle);
                }
            }
        }
        if (table.hasTotals()) {
            Row total = sheet.createRow(row++);
            for (int c = 0; c < table.headers().size(); c++) {
                String value = c < table.totals().size() ? table.totals().get(c) : "—";
                Cell cell = total.createCell(c);
                trackWidth(widths, c, value);
                BigDecimal parsed = table.numericColumns() != null && table.numericColumns().contains(c)
                        ? parseNumber(value) : null;
                if (parsed != null) cell.setCellValue(parsed.doubleValue());
                else cell.setCellValue(StudioDataResolver.orDash(value));
                cell.setCellStyle(totalStyle);
            }
        }
        return row + 1;
    }

    private static int metaRow(Sheet sheet, int row, String k1, String v1, String k2, String v2,
                               CellStyle labelStyle, CellStyle bodyStyle, List<Integer> widths) {
        Row r = sheet.createRow(row++);
        cell(r, 0, k1, labelStyle, widths);
        cell(r, 1, StudioDataResolver.orDash(v1), bodyStyle, widths);
        cell(r, 2, k2, labelStyle, widths);
        cell(r, 3, StudioDataResolver.orDash(v2), bodyStyle, widths);
        return row;
    }

    private static int sectionHeading(Sheet sheet, int row, String text, CellStyle style, List<Integer> widths) {
        Row r = sheet.createRow(row++);
        cell(r, 0, text.toUpperCase(java.util.Locale.ROOT), style, widths);
        return row;
    }

    private static int cellRow(Sheet sheet, int row, String text, CellStyle style, List<Integer> widths) {
        Row r = sheet.createRow(row++);
        cell(r, 0, text, style, widths);
        return row;
    }

    private static Cell cell(Row row, int col, String value, CellStyle style, List<Integer> widths) {
        Cell cell = row.createCell(col);
        cell.setCellValue(StudioDataResolver.orDash(value));
        cell.setCellStyle(style);
        trackWidth(widths, col, value);
        return cell;
    }

    private static void trackWidth(List<Integer> widths, int col, String value) {
        while (widths.size() <= col) widths.add(14);
        int len = value == null ? 0 : value.lines().mapToInt(String::length).max().orElse(0);
        widths.set(col, Math.max(widths.get(col), Math.min(68, len)));
    }

    private static BigDecimal parseNumber(String value) {
        if (value == null) return null;
        try {
            return new BigDecimal(value.replaceAll("[^0-9.\\-]", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Font font(XSSFWorkbook wb, int size, boolean bold, int rgb) {
        Font f = wb.createFont();
        f.setFontHeightInPoints((short) size);
        f.setBold(bold);
        f.setColor((short) rgb);
        f.setFontName("Calibri");
        return f;
    }

    private static CellStyle style(XSSFWorkbook wb, Font font, Integer fillRgb, boolean border) {
        CellStyle style = wb.createCellStyle();
        style.setFont(font);
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        if (fillRgb != null) {
            style.setFillForegroundColor(new XSSFColor(new Color(fillRgb), new DefaultIndexedColorMap()));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        if (border) {
            style.setBorderBottom(BorderStyle.THIN);
            style.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        }
        return style;
    }

    private static String safeSheetName(String name) {
        String cleaned = StringFormatUtil.sanitizeFilename(name, "Document").replaceAll("[\\[\\]:*?/\\\\]", "_");
        return cleaned.length() > 28 ? cleaned.substring(0, 28) : cleaned;
    }
}
