package com.hrms.studio;

import com.hrms.pdf.PdfTheme;
import com.hrms.util.HashUtil;
import com.hrms.util.StringFormatUtil;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.http.HttpStatus;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DocumentDesign {

    private static final float HEADER_HEIGHT = 134f;
    private static final float FOOTER_RESERVE = 84f;
    private static final int QR_MODULES = 25;

    private DocumentDesign() {
    }

    public static byte[] renderPdf(DocumentSpec spec) {
        Rectangle pageSize = spec.landscape() ? PageSize.A4.rotate() : PageSize.A4;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(pageSize, 36, 36, 36, FOOTER_RESERVE);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new StudioPageEvent(spec));
            doc.addTitle(spec.documentType().label() + " - " + spec.referenceNo());
            doc.addSubject(spec.documentType().description());
            doc.addCreator(spec.organizationName() + " HRMS Document Studio");
            doc.addKeywords(String.join(", ", spec.documentType().name(),
                    spec.referenceNo() == null ? "" : spec.referenceNo(),
                    spec.verificationToken() == null ? "" : spec.verificationToken()));
            doc.open();

            Color accent = parseColor(spec.accentColor(), PdfTheme.AMBER);
            if (spec.showLetterhead()) {
                drawLetterhead(writer.getDirectContent(), pageSize, spec, accent);
                Paragraph spacer = new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 1f));
                spacer.setLeading(HEADER_HEIGHT - 4f);
                doc.add(spacer);
            } else {
                Paragraph header = new Paragraph(spec.title(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, PdfTheme.NAVY));
                header.setSpacingAfter(12);
                doc.add(header);
            }

            addRecipient(doc, spec);
            addKeyValues(doc, spec.keyValues(), accent);
            addParagraphs(doc, spec.paragraphs());

            if (spec.hasTable()) {
                doc.add(PdfTheme.sectionHeading("Record Details"));
                addTable(doc, spec.table(), accent);
            }

            for (DocumentSection section : spec.sections()) {
                if (section == null) continue;
                if (section.heading() != null && !section.heading().isBlank()) {
                    doc.add(PdfTheme.sectionHeading(section.heading()));
                }
                addParagraphs(doc, section.paragraphs());
                addKeyValues(doc, section.keyValues(), accent);
                if (section.table() != null && !section.table().isEmpty()) {
                    addTable(doc, section.table(), accent);
                }
                addCallout(doc, section.callout(), accent);
            }

            addCallout(doc, spec.callout(), accent);
            if (spec.showSignature()) {
                addSignatureBlock(doc, spec, accent);
            }
            doc.close();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to render corporate PDF: " + ex.getMessage(), ex);
        }
        return out.toByteArray();
    }

    public static String formatInr(BigDecimal amount) {
        return StudioDataResolver.money(amount);
    }

    public static Color parseColor(String hex, Color fallback) {
        if (hex == null || hex.isBlank()) return fallback;
        try {
            String clean = hex.trim().replaceFirst("^#", "");
            if (clean.length() == 3) {
                clean = "" + clean.charAt(0) + clean.charAt(0)
                        + clean.charAt(1) + clean.charAt(1)
                        + clean.charAt(2) + clean.charAt(2);
            }
            if (clean.length() != 6) return fallback;
            return new Color(Integer.parseInt(clean, 16));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static void drawLetterhead(PdfContentByte cb, Rectangle page, DocumentSpec spec, Color accent) {
        float left = page.getLeft();
        float right = page.getRight();
        float top = page.getTop();
        float bottom = top - HEADER_HEIGHT;

        cb.saveState();
        int bands = 14;
        float bandHeight = HEADER_HEIGHT / bands;
        for (int i = 0; i < bands; i++) {
            float t = i / (float) (bands - 1);
            int r = (int) (PdfTheme.NAVY.getRed() + (PdfTheme.NAVY_LIGHT.getRed() - PdfTheme.NAVY.getRed()) * t);
            int g = (int) (PdfTheme.NAVY.getGreen() + (PdfTheme.NAVY_LIGHT.getGreen() - PdfTheme.NAVY.getGreen()) * t);
            int b = (int) (PdfTheme.NAVY.getBlue() + (PdfTheme.NAVY_LIGHT.getBlue() - PdfTheme.NAVY.getBlue()) * t);
            cb.setColorFill(new Color(r, g, b));
            cb.rectangle(left, top - (i + 1) * bandHeight, right - left, bandHeight + 0.5f);
            cb.fill();
        }
        cb.setColorFill(accent);
        cb.rectangle(left, bottom, right - left, 3.2f);
        cb.fill();

        float badgeWidth = 124f;
        cb.setColorFill(accent);
        cb.roundRectangle(left + 4, top - 32, badgeWidth, 16, 5);
        cb.fill();
        Font badgeFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, Color.WHITE);
        String badge = spec.category() == null ? "HR DOCUMENT" : spec.category().name().replace('_', ' ');
        ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                new Phrase(badge, badgeFont), left + 4 + badgeWidth / 2, top - 27.2f, 0);

        float textLeft = left + 4;
        ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase(safeUpper(spec.organizationName()), PdfTheme.SUBTITLE), textLeft, top - 50, 0);
        if (spec.organizationTagline() != null && !spec.organizationTagline().isBlank()) {
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                    new Phrase(spec.organizationTagline(), FontFactory.getFont(FontFactory.HELVETICA, 8f, new Color(203, 213, 225))),
                    textLeft, top - 63, 0);
        }

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 17f, Color.WHITE);
        ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase(StringFormatUtil.safeTruncate(spec.title(), 74), titleFont), textLeft, top - 87, 0);

        if (spec.subtitle() != null && !spec.subtitle().isBlank()) {
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                    new Phrase(spec.subtitle(), FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new Color(226, 232, 240))),
                    textLeft, top - 102, 0);
        }

        String meta = "Ref: " + StringFormatUtil.nullToEmpty(spec.referenceNo())
                + "   |   Issued: " + com.hrms.util.DateTimeUtil.formatDate(spec.issueDate())
                + "   |   " + spec.documentType().code();
        ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase(meta, FontFactory.getFont(FontFactory.HELVETICA, 8f, new Color(253, 230, 138))),
                textLeft, top - 118, 0);

        drawMonogram(cb, right - 44, top - 68, 24, spec.organizationName(), accent);
        cb.restoreState();
    }

    private static void drawMonogram(PdfContentByte cb, float cx, float cy, float radius,
                                     String orgName, Color accent) {
        cb.saveState();
        cb.setColorFill(new Color(255, 255, 255, 26));
        cb.setColorStroke(accent);
        cb.setLineWidth(1.8f);
        cb.circle(cx, cy, radius);
        cb.fillStroke();
        cb.setColorStroke(new Color(255, 255, 255, 90));
        cb.setLineWidth(0.6f);
        cb.circle(cx, cy, radius - 3.5f);
        cb.stroke();
        Font mono = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15f, Color.WHITE);
        ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                new Phrase(StringFormatUtil.initials(orgName), mono), cx, cy - 5f, 0);
        cb.restoreState();
    }

    private static void addRecipient(Document doc, DocumentSpec spec) {
        if (spec.recipientName() == null || spec.recipientName().isBlank()) return;
        Paragraph recipient = new Paragraph();
        recipient.setSpacingBefore(8);
        recipient.setSpacingAfter(10);
        recipient.add(new Chunk("TO,", PdfTheme.SMALL));
        recipient.add(new Chunk("\n" + spec.recipientName(), PdfTheme.BODY_BOLD));
        if (spec.recipientLines() != null && !spec.recipientLines().isBlank()) {
            recipient.add(new Chunk("\n" + spec.recipientLines(), PdfTheme.SMALL));
        }
        doc.add(recipient);
    }

    private static void addKeyValues(Document doc, Map<String, String> values, Color accent) {
        if (values == null || values.isEmpty()) return;
        PdfPTable grid = new PdfPTable(new float[]{1.35f, 2.65f, 1.35f, 2.65f});
        grid.setWidthPercentage(100);
        grid.setSpacingAfter(10);
        int index = 0;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            PdfPCell label = PdfTheme.kvLabelCell(entry.getKey());
            label.setBorderColorLeft(accent);
            label.setBorderWidthLeft(1.2f);
            grid.addCell(label);
            grid.addCell(PdfTheme.kvValueCell(entry.getValue()));
            index++;
            if (index % 2 == 0 && hasMore(values, index)) {
                grid.addCell(PdfTheme.kvLabelCell(""));
                grid.addCell(PdfTheme.kvValueCell(""));
            }
        }
        doc.add(grid);
    }

    private static boolean hasMore(Map<String, String> values, int consumed) {
        return consumed < values.size();
    }

    private static void addParagraphs(Document doc, List<String> paragraphs) {
        if (paragraphs == null) return;
        for (String text : paragraphs) {
            if (text == null || text.isBlank()) continue;
            Paragraph p = new Paragraph(text.trim(), PdfTheme.BODY);
            p.setAlignment(Element.ALIGN_JUSTIFIED);
            p.setLeading(15f);
            p.setSpacingAfter(8);
            doc.add(p);
        }
    }

    private static void addTable(Document doc, DocumentTable table, Color accent) {
        List<String> headers = table.headers();
        int cols = headers.size();
        PdfPTable pdfTable = new PdfPTable(cols);
        pdfTable.setWidthPercentage(100);
        pdfTable.setHeaderRows(1);
        pdfTable.setSpacingAfter(10);
        try {
            pdfTable.setWidths(widths(cols, table));
        } catch (Exception ignored) {
        }
        for (int c = 0; c < cols; c++) {
            PdfPCell cell = PdfTheme.headerCell(headers.get(c), table.alignment(c));
            cell.setBorderColorBottom(accent);
            pdfTable.addCell(cell);
        }
        int rowIndex = 0;
        for (List<String> row : table.safeRows()) {
            boolean striped = rowIndex++ % 2 == 1;
            for (int c = 0; c < cols; c++) {
                String val = c < row.size() ? row.get(c) : "—";
                Font font = table.alignment(c) == Element.ALIGN_RIGHT ? PdfTheme.BODY_BOLD : PdfTheme.BODY;
                pdfTable.addCell(PdfTheme.dataCell(val, table.alignment(c), striped, font));
            }
        }
        if (table.hasTotals()) {
            for (int c = 0; c < cols; c++) {
                String val = c < table.totals().size() ? table.totals().get(c) : "—";
                PdfPCell cell = new PdfPCell(new Phrase(val, PdfTheme.TH));
                cell.setBackgroundColor(PdfTheme.NAVY);
                cell.setBorderColor(PdfTheme.NAVY);
                cell.setHorizontalAlignment(table.alignment(c));
                cell.setPadding(7);
                pdfTable.addCell(cell);
            }
        }
        doc.add(pdfTable);
    }

    private static float[] widths(int cols, DocumentTable table) {
        float[] result = new float[cols];
        for (int i = 0; i < cols; i++) {
            result[i] = table.alignment(i) == Element.ALIGN_RIGHT ? 1.35f : 1.85f;
        }
        return result;
    }

    private static void addCallout(Document doc, String text, Color accent) {
        if (text == null || text.isBlank()) return;
        PdfPTable box = new PdfPTable(1);
        box.setWidthPercentage(100);
        box.setSpacingAfter(10);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PdfTheme.EMERALD_BG);
        cell.setBorderColor(PdfTheme.BORDER);
        cell.setBorderColorLeft(accent);
        cell.setBorderWidthLeft(3.5f);
        cell.setPadding(10);
        cell.addElement(new Paragraph(text.trim(), PdfTheme.BODY_BOLD));
        box.addCell(cell);
        doc.add(box);
    }

    private static void addSignatureBlock(Document doc, DocumentSpec spec, Color accent) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingBefore(24);
        table.setSpacingAfter(8);

        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.NO_BORDER);
        left.setPaddingLeft(2);
        left.setPaddingRight(18);
        left.addElement(new Paragraph(StringFormatUtil.nullToEmpty(spec.signatureLeftLabel())
                .replace("\n", "   "), PdfTheme.BODY_BOLD));
        left.addElement(new Paragraph("\n\n______________________________", PdfTheme.SMALL));

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setPaddingLeft(18);
        right.addElement(new Paragraph(StringFormatUtil.nullToEmpty(spec.signatureRightLabel())
                .replace("\n", "   "), PdfTheme.BODY_BOLD));
        right.addElement(new Paragraph("\n\n______________________________", PdfTheme.SMALL));

        table.addCell(left);
        table.addCell(right);
        doc.add(table);

        Paragraph note = new Paragraph("System-generated document · Authenticity verifiable via HRMS Document Studio"
                + (spec.checksumSnippet() != null ? " · SHA-256: " + spec.checksumSnippet() : ""), PdfTheme.SMALL);
        note.setSpacingBefore(4);
        doc.add(note);
    }

    private static String safeUpper(String value) {
        return value == null || value.isBlank() ? "ORGANIZATION HRMS PORTAL" : value.toUpperCase(Locale.ROOT);
    }

    private static final class StudioPageEvent extends PdfPageEventHelper {

        private final DocumentSpec spec;

        private StudioPageEvent(DocumentSpec spec) {
            this.spec = spec;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            drawWatermark(writer.getDirectContentUnder(), document);
            drawVerificationFooter(writer.getDirectContent(), document);
            new PdfTheme.FooterPageEvent(spec.documentType().label()).onEndPage(writer, document);
        }

        private void drawWatermark(PdfContentByte cb, Document document) {
            String text = spec.watermark();
            if (text == null || text.isBlank()) return;
            float cx = (document.left() + document.right()) / 2;
            float cy = (document.bottom() + document.top()) / 2;
            double angle = Math.toRadians(40);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            PdfGState gstate = new PdfGState();
            gstate.setFillOpacity(0.08f);
            cb.saveState();
            cb.setGState(gstate);
            cb.concatCTM(cos, sin, -sin, cos, cx, cy);
            Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 56f, PdfTheme.NAVY_LIGHT);
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase(text.toUpperCase(Locale.ROOT), font), 0, 0, 0);
            cb.restoreState();
        }

        private void drawVerificationFooter(PdfContentByte cb, Document document) {
            float left = document.left();
            float right = document.right();
            float baseY = document.bottom() + 8;
            float size = 40f;

            cb.saveState();
            cb.setColorStroke(PdfTheme.BORDER);
            cb.setLineWidth(0.6f);
            cb.moveTo(left, baseY + size + 6);
            cb.lineTo(right, baseY + size + 6);
            cb.stroke();

            if (spec.showQrVerification()) {
                drawQrMatrix(cb, "HRMS-VERIFY:" + StringFormatUtil.nullToEmpty(spec.verificationToken()),
                        left, baseY, size);
                float textX = left + size + 10;
                String shortToken = spec.verificationToken() == null ? "—"
                        : spec.verificationToken().substring(0, Math.min(16, spec.verificationToken().length()));
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                        new Phrase("Verify authenticity · HRMS-VERIFY:" + shortToken,
                                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, PdfTheme.NAVY)),
                        textX, baseY + 28, 0);
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                        new Phrase("SHA-256: " + StringFormatUtil.nullToEmpty(spec.checksumSnippet()),
                                PdfTheme.SMALL),
                        textX, baseY + 16, 0);
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                        new Phrase("Issued by " + StringFormatUtil.nullToEmpty(spec.organizationName())
                                + " · " + StringFormatUtil.nullToEmpty(spec.referenceNo()), PdfTheme.SMALL),
                        textX, baseY + 4, 0);
            } else {
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                        new Phrase("Document Ref: " + StringFormatUtil.nullToEmpty(spec.referenceNo())
                                + " · " + StringFormatUtil.nullToEmpty(spec.organizationName()), PdfTheme.SMALL),
                        left, baseY + 20, 0);
            }
            cb.restoreState();
        }

        private void drawQrMatrix(PdfContentByte cb, String payload, float x, float y, float size) {
            float quiet = 1.5f;
            float module = (size - quiet * 2) / QR_MODULES;
            byte[] digest = HashUtil.sha256Hex(payload == null ? "" : payload)
                    .getBytes(StandardCharsets.UTF_8);
            boolean[][] grid = new boolean[QR_MODULES][QR_MODULES];
            int bitIndex = 0;
            for (int r = 0; r < QR_MODULES; r++) {
                for (int c = 0; c < QR_MODULES; c++) {
                    int bytePos = bitIndex / 8;
                    int bitPos = bitIndex % 8;
                    grid[r][c] = ((digest[bytePos % digest.length] >> bitPos) & 1) == 1;
                    bitIndex++;
                }
            }
            stampFinder(grid, 0, 0);
            stampFinder(grid, 0, QR_MODULES - 7);
            stampFinder(grid, QR_MODULES - 7, 0);
            for (int i = 8; i < QR_MODULES - 8; i++) {
                grid[6][i] = i % 2 == 0;
                grid[i][6] = i % 2 == 0;
            }
            cb.setColorFill(PdfTheme.NAVY);
            cb.setColorStroke(PdfTheme.BORDER);
            cb.setLineWidth(0.5f);
            cb.rectangle(x, y, size, size);
            cb.stroke();
            for (int r = 0; r < QR_MODULES; r++) {
                for (int c = 0; c < QR_MODULES; c++) {
                    if (!grid[r][c]) continue;
                    cb.rectangle(x + quiet + c * module,
                            y + size - quiet - (r + 1) * module, module + 0.12f, module + 0.12f);
                    cb.fill();
                }
            }
        }

        private void stampFinder(boolean[][] grid, int rowOffset, int colOffset) {
            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 7; c++) {
                    boolean ring = r == 0 || r == 6 || c == 0 || c == 6;
                    boolean core = r >= 2 && r <= 4 && c >= 2 && c <= 4;
                    grid[rowOffset + r][colOffset + c] = ring || core;
                }
            }
            for (int r = -1; r <= 7; r++) {
                int rr = rowOffset + r;
                int cc = colOffset - 1;
                if (rr >= 0 && rr < QR_MODULES && cc >= 0 && cc < QR_MODULES) grid[rr][cc] = false;
                cc = colOffset + 7;
                if (rr >= 0 && rr < QR_MODULES && cc >= 0 && cc < QR_MODULES) grid[rr][cc] = false;
            }
        }
    }
}
