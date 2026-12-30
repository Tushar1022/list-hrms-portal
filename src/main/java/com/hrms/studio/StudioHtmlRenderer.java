package com.hrms.studio;

import com.hrms.util.DateTimeUtil;
import com.hrms.util.HashUtil;
import com.hrms.util.StringFormatUtil;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StudioHtmlRenderer {

    private StudioHtmlRenderer() {
    }

    public static byte[] render(DocumentSpec spec) {
        return html(spec).getBytes(StandardCharsets.UTF_8);
    }

    public static String html(DocumentSpec spec) {
        String accent = sanitizeColor(spec.accentColor());
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>").append(esc(spec.title())).append("</title>")
                .append("<style>")
                .append("* { box-sizing: border-box; }")
                .append("body { font-family: Arial, Helvetica, sans-serif; color: #1e293b; margin: 0; background: #f1f5f9; }")
                .append(".sheet { position: relative; max-width: 820px; margin: 24px auto; background: #fff; "
                        + "box-shadow: 0 6px 28px rgba(11,37,69,.12); overflow: hidden; }")
                .append(".watermark { position: absolute; top: 42%; left: 50%; transform: translate(-50%,-50%) rotate(-40deg); "
                        + "font-size: 76px; font-weight: 800; letter-spacing: 8px; color: rgba(11,37,69,.07); "
                        + "pointer-events: none; white-space: nowrap; z-index: 0; }")
                .append(".content { position: relative; z-index: 1; padding: 28px 42px 36px; }")
                .append(".banner { background: linear-gradient(135deg, #0b2545, #16406f); color: #fff; "
                        + "padding: 22px 42px 20px; border-bottom: 4px solid ").append(accent).append("; }")
                .append(".badge { display: inline-block; background: ").append(accent)
                .append("; color: #fff; font-size: 10px; font-weight: 700; letter-spacing: 1.4px; "
                        + "padding: 4px 10px; border-radius: 4px; text-transform: uppercase; }")
                .append(".org { margin: 12px 0 0; font-size: 11px; letter-spacing: 1.6px; color: #fde68a; font-weight: 700; }")
                .append(".tagline { margin: 2px 0 0; font-size: 10px; color: #cbd5e1; }")
                .append(".banner-row { display: flex; justify-content: space-between; align-items: flex-end; gap: 16px; }")
                .append("h1 { font-size: 22px; margin: 10px 0 2px; letter-spacing: .3px; }")
                .append(".subtitle { font-size: 11px; color: #e2e8f0; margin: 0; }")
                .append(".meta { font-size: 10px; color: #fde68a; margin-top: 8px; }")
                .append(".monogram { width: 56px; height: 56px; border: 2px solid ").append(accent)
                .append("; border-radius: 50%; display: flex; align-items: center; justify-content: center; "
                        + "font-size: 20px; font-weight: 700; color: #fff; background: rgba(255,255,255,.08); }")
                .append(".recipient { margin: 18px 0; font-size: 12px; line-height: 1.55; }")
                .append(".recipient .label { font-size: 10px; color: #64748b; font-weight: 700; letter-spacing: 1px; }")
                .append(".kv { width: 100%; border-collapse: collapse; margin: 12px 0 18px; font-size: 12px; }")
                .append(".kv th, .kv td { border: 1px solid #e2e8f0; padding: 8px 10px; text-align: left; vertical-align: top; }")
                .append(".kv th { background: #f8fafc; color: #64748b; font-size: 10px; text-transform: uppercase; "
                        + "letter-spacing: .6px; width: 22%; border-left: 3px solid ").append(accent).append("; }")
                .append(".kv td { font-weight: 600; }")
                .append("h2 { font-size: 12px; text-transform: uppercase; letter-spacing: 1px; color: #0b2545; "
                        + "margin: 22px 0 8px; border-bottom: 1px solid #e2e8f0; padding-bottom: 5px; }")
                .append("p { font-size: 12.5px; line-height: 1.7; text-align: justify; margin: 0 0 10px; }")
                .append("table.data { width: 100%; border-collapse: collapse; font-size: 11px; margin: 10px 0 16px; }")
                .append("table.data thead th { background: #16406f; color: #fff; padding: 8px; text-align: left; border: 1px solid #0b2545; }")
                .append("table.data tbody td { border: 1px solid #e2e8f0; padding: 7px 8px; }")
                .append("table.data tbody tr:nth-child(even) { background: #f8fafc; }")
                .append("table.data tfoot td { background: #0b2545; color: #fff; font-weight: 700; padding: 8px; border: 1px solid #0b2545; }")
                .append(".num { text-align: right; }")
                .append(".callout { background: #ecfdf5; border: 1px solid #e2e8f0; border-left: 4px solid ")
                .append(accent).append("; padding: 11px 14px; font-size: 12px; font-weight: 600; margin: 14px 0; }")
                .append(".signatures { display: flex; gap: 36px; margin-top: 38px; }")
                .append(".signatures div { flex: 1; font-size: 11px; font-weight: 700; white-space: pre-line; }")
                .append(".line { margin-top: 42px; border-top: 1px solid #94a3b8; font-size: 10px; color: #64748b; padding-top: 4px; }")
                .append(".footer { border-top: 1px solid #e2e8f0; padding: 14px 42px 20px; display: flex; "
                        + "align-items: center; gap: 14px; background: #f8fafc; }")
                .append(".footer .note { flex: 1; font-size: 10px; color: #64748b; line-height: 1.5; }")
                .append(".footer strong { color: #0b2545; }")
                .append("@media print { body { background: #fff; } .sheet { margin: 0; max-width: none; "
                        + "box-shadow: none; } @page { size: A4; margin: 12mm; } }")
                .append("</style></head><body><div class=\"sheet\">");

        if (spec.showLetterhead()) {
            sb.append("<div class=\"banner\">")
                    .append("<span class=\"badge\">").append(esc(categoryLabel(spec))).append("</span>")
                    .append("<div class=\"banner-row\"><div>")
                    .append("<div class=\"org\">").append(esc(upper(spec.organizationName()))).append("</div>")
                    .append("<div class=\"tagline\">").append(esc(spec.organizationTagline())).append("</div>")
                    .append("<h1>").append(esc(spec.title())).append("</h1>")
                    .append("<p class=\"subtitle\">").append(esc(spec.subtitle())).append("</p>")
                    .append("<div class=\"meta\">Ref: ").append(esc(spec.referenceNo()))
                    .append(" &nbsp;|&nbsp; Issued: ").append(esc(DateTimeUtil.formatDate(spec.issueDate())))
                    .append(" &nbsp;|&nbsp; ").append(esc(spec.documentType().code())).append("</div>")
                    .append("</div><div class=\"monogram\">")
                    .append(esc(StringFormatUtil.initials(spec.organizationName())))
                    .append("</div></div></div>");
        } else {
            sb.append("<div class=\"content\"><h1 style=\"color:#0b2545\">").append(esc(spec.title())).append("</h1></div>");
        }

        sb.append("<div class=\"content\">");
        if (spec.watermark() != null && !spec.watermark().isBlank()) {
            sb.append("<div class=\"watermark\">").append(esc(spec.watermark().toUpperCase(Locale.ROOT))).append("</div>");
        }
        if (spec.recipientName() != null && !spec.recipientName().isBlank()) {
            sb.append("<div class=\"recipient\"><span class=\"label\">TO,</span><br><strong>")
                    .append(esc(spec.recipientName())).append("</strong>");
            if (spec.recipientLines() != null && !spec.recipientLines().isBlank()) {
                sb.append("<br>").append(esc(spec.recipientLines()).replace("\n", "<br>"));
            }
            sb.append("</div>");
        }
        appendKeyValues(sb, spec.keyValues());
        appendParagraphs(sb, spec.paragraphs());
        if (spec.hasTable()) {
            sb.append("<h2>Record Details</h2>");
            appendTable(sb, spec.table());
        }
        for (DocumentSection section : spec.sections()) {
            if (section == null) continue;
            if (section.heading() != null && !section.heading().isBlank()) {
                sb.append("<h2>").append(esc(section.heading())).append("</h2>");
            }
            appendParagraphs(sb, section.paragraphs());
            appendKeyValues(sb, section.keyValues());
            if (section.table() != null && !section.table().isEmpty()) appendTable(sb, section.table());
            appendCallout(sb, section.callout());
        }
        appendCallout(sb, spec.callout());
        if (spec.showSignature()) {
            sb.append("<div class=\"signatures\"><div>")
                    .append(esc(spec.signatureLeftLabel()).replace("\n", "<br>"))
                    .append("<div class=\"line\">Signature &amp; Date</div></div><div>")
                    .append(esc(spec.signatureRightLabel()).replace("\n", "<br>"))
                    .append("<div class=\"line\">Signature &amp; Date</div></div></div>");
        }
        sb.append("</div>");

        if (spec.showQrVerification()) {
            sb.append("<div class=\"footer\">")
                    .append("<div>").append(svgQr(spec.verificationToken())).append("</div>")
                    .append("<div class=\"note\"><strong>Verify authenticity</strong> · HRMS-VERIFY:")
                    .append(esc(shortToken(spec.verificationToken())))
                    .append("<br>SHA-256: ").append(esc(spec.checksumSnippet()))
                    .append("<br>System-generated document · ").append(esc(spec.organizationName()))
                    .append(" · Ref: ").append(esc(spec.referenceNo())).append("</div></div>");
        }
        sb.append("</div></body></html>");
        return sb.toString();
    }

    private static void appendKeyValues(StringBuilder sb, Map<String, String> values) {
        if (values == null || values.isEmpty()) return;
        sb.append("<table class=\"kv\"><tbody>");
        int i = 0;
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (i++ % 2 == 0) sb.append("<tr>");
            sb.append("<th>").append(esc(e.getKey())).append("</th><td>")
                    .append(esc(StudioDataResolver.orDash(e.getValue()))).append("</td>");
            if (i % 2 == 0) sb.append("</tr>");
        }
        if (i % 2 == 1) sb.append("<th></th><td></td></tr>");
        sb.append("</tbody></table>");
    }

    private static void appendParagraphs(StringBuilder sb, List<String> paragraphs) {
        if (paragraphs == null) return;
        for (String p : paragraphs) {
            if (p != null && !p.isBlank()) sb.append("<p>").append(esc(p.trim())).append("</p>");
        }
    }

    private static void appendTable(StringBuilder sb, DocumentTable table) {
        sb.append("<table class=\"data\"><thead><tr>");
        for (int c = 0; c < table.headers().size(); c++) {
            sb.append("<th class=\"").append(table.alignment(c) == com.lowagie.text.Element.ALIGN_RIGHT ? "num" : "")
                    .append("\">").append(esc(table.headers().get(c))).append("</th>");
        }
        sb.append("</tr></thead><tbody>");
        for (List<String> row : table.safeRows()) {
            sb.append("<tr>");
            for (int c = 0; c < table.headers().size(); c++) {
                String value = c < row.size() ? row.get(c) : "—";
                sb.append("<td class=\"").append(table.alignment(c) == com.lowagie.text.Element.ALIGN_RIGHT ? "num" : "")
                        .append("\">").append(esc(StudioDataResolver.orDash(value))).append("</td>");
            }
            sb.append("</tr>");
        }
        sb.append("</tbody>");
        if (table.hasTotals()) {
            sb.append("<tfoot><tr>");
            for (int c = 0; c < table.headers().size(); c++) {
                String value = c < table.totals().size() ? table.totals().get(c) : "—";
                sb.append("<td class=\"").append(table.alignment(c) == com.lowagie.text.Element.ALIGN_RIGHT ? "num" : "")
                        .append("\">").append(esc(value)).append("</td>");
            }
            sb.append("</tr></tfoot>");
        }
        sb.append("</table>");
    }

    private static void appendCallout(StringBuilder sb, String callout) {
        if (callout != null && !callout.isBlank()) {
            sb.append("<div class=\"callout\">").append(esc(callout.trim())).append("</div>");
        }
    }

    private static String svgQr(String token) {
        String payload = "HRMS-VERIFY:" + StringFormatUtil.nullToEmpty(token);
        byte[] digest = HashUtil.sha256Hex(payload).getBytes(StandardCharsets.UTF_8);
        boolean[][] grid = new boolean[25][25];
        int bit = 0;
        for (int r = 0; r < 25; r++) {
            for (int c = 0; c < 25; c++) {
                grid[r][c] = ((digest[(bit / 8) % digest.length] >> (bit % 8)) & 1) == 1;
                bit++;
            }
        }
        stamp(grid, 0, 0);
        stamp(grid, 0, 18);
        stamp(grid, 18, 0);
        StringBuilder svg = new StringBuilder("<svg width=\"56\" height=\"56\" viewBox=\"0 0 27 27\" "
                + "xmlns=\"http://www.w3.org/2000/svg\" role=\"img\" aria-label=\"Verification code\">")
                .append("<rect width=\"27\" height=\"27\" fill=\"#ffffff\"/>");
        for (int r = 0; r < 25; r++) {
            for (int c = 0; c < 25; c++) {
                if (grid[r][c]) {
                    svg.append("<rect x=\"").append(c + 1).append("\" y=\"").append(r + 1)
                            .append("\" width=\"1\" height=\"1\" fill=\"#0b2545\"/>");
                }
            }
        }
        return svg.append("</svg>").toString();
    }

    private static void stamp(boolean[][] grid, int ro, int co) {
        for (int r = 0; r < 7; r++) {
            for (int c = 0; c < 7; c++) {
                grid[ro + r][co + c] = r == 0 || r == 6 || c == 0 || c == 6
                        || (r >= 2 && r <= 4 && c >= 2 && c <= 4);
            }
        }
    }

    private static String shortToken(String token) {
        if (token == null || token.isBlank()) return "—";
        return token.substring(0, Math.min(18, token.length()));
    }

    private static String categoryLabel(DocumentSpec spec) {
        return spec.category() == null ? "HR DOCUMENT" : spec.category().name().replace('_', ' ');
    }

    private static String upper(String value) {
        return value == null ? "ORGANIZATION HRMS PORTAL" : value.toUpperCase(Locale.ROOT);
    }

    private static String sanitizeColor(String color) {
        if (color == null || !color.matches("#[0-9a-fA-F]{3,6}")) return "#D97706";
        return color;
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
