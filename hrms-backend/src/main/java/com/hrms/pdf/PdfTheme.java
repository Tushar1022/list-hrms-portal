package com.hrms.pdf;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Corporate styling palette, table helpers, and header/footer page event for generated PDFs.
 */
public final class PdfTheme {

    public static final Color NAVY = new Color(11, 37, 69);
    public static final Color NAVY_LIGHT = new Color(22, 64, 111);
    public static final Color AMBER = new Color(217, 119, 6);
    public static final Color SLATE_DARK = new Color(30, 41, 59);
    public static final Color SLATE_MUTED = new Color(100, 116, 139);
    public static final Color BORDER = new Color(226, 232, 240);
    public static final Color ZEBRA = new Color(248, 250, 252);
    public static final Color EMERALD_BG = new Color(236, 253, 245);
    public static final Color EMERALD_TEXT = new Color(4, 120, 87);
    public static final Color ROSE_TEXT = new Color(190, 18, 60);

    public static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Color.WHITE);
    public static final Font SUBTITLE = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(253, 230, 138));
    public static final Font SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, NAVY);
    public static final Font BODY = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, SLATE_DARK);
    public static final Font BODY_BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, SLATE_DARK);
    public static final Font SMALL = FontFactory.getFont(FontFactory.HELVETICA, 8, SLATE_MUTED);
    public static final Font TH = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
    public static final Font BIG_AMOUNT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, EMERALD_TEXT);

    private PdfTheme() {
    }

    public static PdfPTable banner(String orgName, String documentTitle, String subtitle) {
        PdfPTable banner = new PdfPTable(1);
        banner.setWidthPercentage(100);
        banner.setSpacingAfter(14);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(NAVY);
        cell.setPadding(16);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColorBottom(AMBER);
        cell.setBorderWidthBottom(3f);

        Paragraph org = new Paragraph(orgName == null ? "ORGANIZATION HRMS PORTAL" : orgName.toUpperCase(), SUBTITLE);
        org.setSpacingAfter(4);
        Paragraph title = new Paragraph(documentTitle, TITLE);
        title.setSpacingAfter(2);
        cell.addElement(org);
        cell.addElement(title);
        if (subtitle != null && !subtitle.isBlank()) {
            cell.addElement(new Paragraph(subtitle, FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(203, 213, 225))));
        }
        banner.addCell(cell);
        return banner;
    }

    public static Paragraph sectionHeading(String text) {
        Paragraph p = new Paragraph(text.toUpperCase(), SECTION);
        p.setSpacingBefore(10);
        p.setSpacingAfter(6);
        return p;
    }

    public static PdfPCell kvLabelCell(String label) {
        PdfPCell c = new PdfPCell(new Phrase(label, SMALL));
        c.setBackgroundColor(ZEBRA);
        c.setBorderColor(BORDER);
        c.setPadding(6);
        return c;
    }

    public static PdfPCell kvValueCell(String value) {
        PdfPCell c = new PdfPCell(new Phrase(value == null || value.isBlank() ? "—" : value, BODY_BOLD));
        c.setBorderColor(BORDER);
        c.setPadding(6);
        return c;
    }

    public static PdfPCell headerCell(String text, int alignment) {
        PdfPCell c = new PdfPCell(new Phrase(text, TH));
        c.setBackgroundColor(NAVY_LIGHT);
        c.setBorderColor(NAVY);
        c.setHorizontalAlignment(alignment);
        c.setPadding(7);
        return c;
    }

    public static PdfPCell dataCell(String text, int alignment, boolean striped, Font font) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "—" : text, font == null ? BODY : font));
        if (striped) c.setBackgroundColor(ZEBRA);
        c.setBorderColor(BORDER);
        c.setHorizontalAlignment(alignment);
        c.setPadding(6);
        return c;
    }

    public static class FooterPageEvent extends PdfPageEventHelper {
        private final String docLabel;
        private final String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"));

        public FooterPageEvent(String docLabel) {
            this.docLabel = docLabel;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            float left = document.left();
            float right = document.right();
            float y = document.bottom() - 16;

            cb.setColorStroke(BORDER);
            cb.setLineWidth(0.5f);
            cb.moveTo(left, y + 10);
            cb.lineTo(right, y + 10);
            cb.stroke();

            Phrase leftText = new Phrase("Confidential · " + docLabel + " · Generated " + timestamp, SMALL);
            Phrase rightText = new Phrase("Page " + writer.getPageNumber(), SMALL);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, leftText, left, y, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, rightText, right, y, 0);
        }
    }
}
