package com.aicode.review.service;

import com.aicode.review.entity.Review;
import com.aicode.review.entity.ReviewFinding;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import com.lowagie.text.pdf.draw.LineSeparator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Generates a professional, letterhead-style PDF code review report:
 * clean typography, thin rules instead of filled "card" boxes, a proper
 * findings-summary table, and numbered detailed findings — closer to a
 * consulting/audit report than a dashboard screenshot.
 */
@Service
public class PdfReportService {

    @Value("${app.report-dir}")
    private String reportDir;

    @Value("${app.report.tagline}")
    private String tagline;

    // ---- Palette: restrained, mostly ink-on-white with one accent color ----
    private static final Color INK = new Color(24, 28, 38);
    private static final Color MUTED = new Color(100, 110, 130);
    private static final Color RULE = new Color(210, 214, 222);
    private static final Color ACCENT = new Color(63, 85, 214);

    private static final Color CRITICAL_COLOR = new Color(178, 34, 34);
    private static final Color HIGH_COLOR = new Color(196, 90, 17);
    private static final Color MEDIUM_COLOR = new Color(161, 121, 4);
    private static final Color LOW_COLOR = new Color(37, 99, 191);
    private static final Color INFO_COLOR = MUTED;

    private static final Font FONT_BRAND = new Font(Font.HELVETICA, 15, Font.BOLD, INK);
    private static final Font FONT_TAGLINE = new Font(Font.HELVETICA, 8, Font.NORMAL, MUTED);
    private static final Font FONT_META = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, MUTED);
    private static final Font FONT_TITLE = new Font(Font.HELVETICA, 19, Font.BOLD, INK);
    private static final Font FONT_SUBTITLE = new Font(Font.HELVETICA, 11, Font.NORMAL, MUTED);
    private static final Font FONT_SECTION = new Font(Font.HELVETICA, 11.5f, Font.BOLD, INK);
    private static final Font FONT_BODY = new Font(Font.HELVETICA, 9.5f, Font.NORMAL, INK);
    private static final Font FONT_BODY_MUTED = new Font(Font.HELVETICA, 9, Font.NORMAL, MUTED);
    private static final Font FONT_TABLE_HEAD = new Font(Font.HELVETICA, 8.5f, Font.BOLD, MUTED);
    private static final Font FONT_TABLE_VALUE = new Font(Font.HELVETICA, 10, Font.BOLD, INK);
    private static final Font FONT_SCORE_BIG = new Font(Font.HELVETICA, 26, Font.BOLD);
    private static final Font FONT_FINDING_NUM = new Font(Font.HELVETICA, 10.5f, Font.BOLD, INK);
    private static final Font FONT_LABEL_BOLD = new Font(Font.HELVETICA, 9, Font.BOLD, INK);

    public String generatePdf(String projectName, Review review, List<ReviewFinding> findings, String userDisplayName) throws Exception {
        Files.createDirectories(Paths.get(reportDir));
        String fileName = "review_" + review.getId() + ".pdf";
        Path outputPath = Paths.get(reportDir, fileName);

        String brandName = buildBrandName(userDisplayName);

        Document document = new Document(PageSize.A4, 46, 46, 32, 46);
        PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(outputPath.toFile()));
        writer.setPageEvent(new LetterheadPageEvent(brandName));
        document.open();

        addLetterhead(document, review, brandName);
        addTitleBlock(document, projectName);
        addExecutiveSummaryRow(document, review, findings);
        document.add(sectionSpacer());
        addSummaryNarrative(document, review);
        document.add(sectionSpacer());
        addMetricsTable(document, review);
        document.add(sectionSpacer());
        addFindingsBreakdown(document, findings);
        document.add(sectionSpacer());
        addDetailedFindings(document, findings);

        document.close();
        return outputPath.toString();
    }

    // ---------------------------------------------------------------------
    // Letterhead
    // ---------------------------------------------------------------------
    private void addLetterhead(Document document, Review review, String brandName) throws DocumentException {
        PdfPTable head = new PdfPTable(new float[]{3f, 2f});
        head.setWidthPercentage(100);

        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.NO_BORDER);
        left.setPaddingBottom(4);
        Paragraph brand = new Paragraph(brandName.toUpperCase(), FONT_BRAND);
        Paragraph tag = new Paragraph(tagline, FONT_TAGLINE);
        tag.setSpacingBefore(1);
        left.addElement(brand);
        left.addElement(tag);
        head.addCell(left);

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_BOTTOM);

        String generated = review.getCreatedAt() != null
                ? review.getCreatedAt().format(DateTimeFormatter.ofPattern("MMM d, yyyy  h:mm a"))
                : "N/A";

        Paragraph reportNo = new Paragraph("Report No.  REV-" + String.format("%05d", review.getId()), FONT_META);
        reportNo.setAlignment(Element.ALIGN_RIGHT);
        Paragraph date = new Paragraph("Generated  " + generated, FONT_META);
        date.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(reportNo);
        right.addElement(date);
        head.addCell(right);

        document.add(head);

        document.add(new Chunk(new LineSeparator(1.1f, 100, ACCENT, Element.ALIGN_LEFT, -2)));
        document.add(spacerParagraph(14));
    }

    // ---------------------------------------------------------------------
    // Title block
    // ---------------------------------------------------------------------
    private void addTitleBlock(Document document, String projectName) throws DocumentException {
        Paragraph title = new Paragraph("Code Review Report", FONT_TITLE);
        title.setSpacingAfter(2);
        document.add(title);

        Paragraph subtitle = new Paragraph("Project: " + (projectName == null ? "Untitled" : projectName), FONT_SUBTITLE);
        subtitle.setSpacingAfter(16);
        document.add(subtitle);
    }

    // ---------------------------------------------------------------------
    // Executive summary row: big score + a thin-ruled key facts table
    // ---------------------------------------------------------------------
    private void addExecutiveSummaryRow(Document document, Review review, List<ReviewFinding> findings) throws DocumentException {
        int score = review.getReviewScore() == null ? 0 : review.getReviewScore();
        Color scoreColor = score >= 80 ? new Color(21, 128, 61) : score >= 50 ? new Color(161, 98, 7) : new Color(153, 27, 27);
        String verdict = score >= 80 ? "Production-ready with minor polish"
                : score >= 50 ? "Needs attention before release"
                : "Significant issues require remediation";

        PdfPTable row = new PdfPTable(new float[]{1.1f, 2.9f});
        row.setWidthPercentage(100);
        row.getDefaultCell().setBorder(Rectangle.NO_BORDER);

        PdfPCell scoreCell = new PdfPCell();
        scoreCell.setBorder(Rectangle.NO_BORDER);
        scoreCell.setPaddingRight(18);
        Paragraph scoreLabel = new Paragraph("OVERALL QUALITY SCORE", FONT_TABLE_HEAD);
        scoreLabel.setSpacingAfter(6);
        Font scoreFontColored = new Font(FONT_SCORE_BIG.getFamily(), FONT_SCORE_BIG.getSize(), FONT_SCORE_BIG.getStyle(), scoreColor);
        Paragraph scoreValue = new Paragraph();
        scoreValue.setLeading(FONT_SCORE_BIG.getSize() * 1.15f);
        scoreValue.add(new Chunk(String.valueOf(score), scoreFontColored));
        scoreValue.add(new Chunk(" / 100", new Font(Font.HELVETICA, 12, Font.NORMAL, MUTED)));
        Paragraph verdictP = new Paragraph(verdict, new Font(Font.HELVETICA, 9, Font.ITALIC, MUTED));
        verdictP.setSpacingBefore(8);
        scoreCell.addElement(scoreLabel);
        scoreCell.addElement(scoreValue);
        scoreCell.addElement(verdictP);
        row.addCell(scoreCell);

        PdfPCell factsCell = new PdfPCell();
        factsCell.setBorder(Rectangle.BOX);
        factsCell.setBorderColor(RULE);
        factsCell.setBorderWidth(0.75f);
        factsCell.setPadding(12);

        PdfPTable facts = new PdfPTable(4);
        facts.setWidthPercentage(100);
        addFactCell(facts, "Files/Classes", String.valueOf(nz(review.getNumClasses())));
        addFactCell(facts, "Methods", String.valueOf(nz(review.getNumMethods())));
        addFactCell(facts, "Lines of Code", String.valueOf(nz(review.getLinesOfCode())));
        addFactCell(facts, "Total Findings", String.valueOf(findings.size()));
        factsCell.addElement(facts);
        row.addCell(factsCell);

        document.add(row);
    }

    private void addFactCell(PdfPTable table, String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph v = new Paragraph(value, FONT_TABLE_VALUE);
        v.setAlignment(Element.ALIGN_CENTER);
        Paragraph l = new Paragraph(label, FONT_TABLE_HEAD);
        l.setAlignment(Element.ALIGN_CENTER);
        l.setSpacingBefore(2);
        cell.addElement(v);
        cell.addElement(l);
        table.addCell(cell);
    }

    // ---------------------------------------------------------------------
    // Narrative summary
    // ---------------------------------------------------------------------
    private void addSummaryNarrative(Document document, Review review) throws DocumentException {
        document.add(sectionHeading("1.  Executive Summary"));
        Paragraph body = new Paragraph(
                review.getSummary() == null || review.getSummary().isBlank()
                        ? "No summary was generated for this review."
                        : review.getSummary(),
                FONT_BODY);
        body.setAlignment(Element.ALIGN_JUSTIFIED);
        body.setSpacingBefore(4);
        document.add(body);
    }

    // ---------------------------------------------------------------------
    // Metrics table - thin horizontal rules, zebra shading, no heavy fills
    // ---------------------------------------------------------------------
    private void addMetricsTable(Document document, Review review) throws DocumentException {
        document.add(sectionHeading("2.  Complexity & Maintainability Metrics"));

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        table.setWidths(new float[]{1.6f, 1f});

        addMetricRow(table, "Number of Classes", String.valueOf(nz(review.getNumClasses())), true);
        addMetricRow(table, "Number of Methods", String.valueOf(nz(review.getNumMethods())), false);
        addMetricRow(table, "Lines of Code", String.valueOf(nz(review.getLinesOfCode())), true);
        addMetricRow(table, "Average Method Length", String.valueOf(review.getAverageMethodLength()), false);
        addMetricRow(table, "Cyclomatic Complexity", String.valueOf(review.getCyclomaticComplexity()), true);
        addMetricRow(table, "Maintainability Index", String.valueOf(review.getMaintainabilityIndex()) + " / 100", false);

        document.add(table);
    }

    private void addMetricRow(PdfPTable table, String label, String value, boolean shaded) {
        Color bg = shaded ? new Color(248, 249, 251) : Color.WHITE;

        PdfPCell labelCell = new PdfPCell(new Phrase(label, FONT_BODY));
        labelCell.setBackgroundColor(bg);
        labelCell.setBorder(Rectangle.BOTTOM);
        labelCell.setBorderColor(RULE);
        labelCell.setBorderWidth(0.5f);
        labelCell.setPadding(6);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, FONT_TABLE_VALUE));
        valueCell.setBackgroundColor(bg);
        valueCell.setBorder(Rectangle.BOTTOM);
        valueCell.setBorderColor(RULE);
        valueCell.setBorderWidth(0.5f);
        valueCell.setPadding(6);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(valueCell);
    }

    // ---------------------------------------------------------------------
    // Findings breakdown by severity - compact summary table
    // ---------------------------------------------------------------------
    private void addFindingsBreakdown(Document document, List<ReviewFinding> findings) throws DocumentException {
        document.add(sectionHeading("3.  Findings Summary"));

        Map<String, Long> counts = new TreeMap<>();
        for (ReviewFinding f : findings) {
            String sev = f.getSeverity() == null ? "INFO" : f.getSeverity();
            counts.merge(sev, 1L, Long::sum);
        }
        String[] order = {"CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"};

        PdfPTable table = new PdfPTable(order.length);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);

        for (String sev : order) {
            PdfPCell head = new PdfPCell(new Phrase(sev, FONT_TABLE_HEAD));
            head.setBorder(Rectangle.BOTTOM);
            head.setBorderColor(RULE);
            head.setBorderWidth(1f);
            head.setHorizontalAlignment(Element.ALIGN_CENTER);
            head.setPadding(5);
            table.addCell(head);
        }
        for (String sev : order) {
            long count = counts.getOrDefault(sev, 0L);
            PdfPCell cell = new PdfPCell(new Phrase(String.valueOf(count),
                    new Font(Font.HELVETICA, 13, Font.BOLD, severityColor(sev))));
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPaddingTop(6);
            table.addCell(cell);
        }

        document.add(table);
    }

    // ---------------------------------------------------------------------
    // Detailed findings - numbered, ruled entries (no filled boxes)
    // ---------------------------------------------------------------------
    private void addDetailedFindings(Document document, List<ReviewFinding> findings) throws DocumentException {
        document.add(sectionHeading("4.  Detailed Findings"));

        if (findings.isEmpty()) {
            Paragraph none = new Paragraph("No issues were identified during this review.", FONT_BODY_MUTED);
            none.setSpacingBefore(6);
            document.add(none);
            return;
        }

        int index = 1;
        for (ReviewFinding f : findings) {
            document.add(findingEntry(index++, f));
        }
    }

    private PdfPTable findingEntry(int index, ReviewFinding f) throws DocumentException {
        PdfPTable wrapper = new PdfPTable(1);
        wrapper.setWidthPercentage(100);
        wrapper.setSpacingBefore(10);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(RULE);
        cell.setBorderWidth(0.75f);
        cell.setPaddingTop(8);
        cell.setPaddingBottom(2);

        // Heading line: "4.1  CRITICAL  ·  Issue title"
        Paragraph headingLine = new Paragraph();
        headingLine.add(new Chunk(index + ".  ", FONT_FINDING_NUM));
        headingLine.add(new Chunk((f.getSeverity() == null ? "INFO" : f.getSeverity()) + "  ",
                new Font(Font.HELVETICA, 9, Font.BOLD, severityColor(f.getSeverity()))));
        headingLine.add(new Chunk(" ·  " + f.getIssue(), FONT_FINDING_NUM));
        cell.addElement(headingLine);

        // Meta line: source + file:line
        String location = "";
        if (f.getFileName() != null && !f.getFileName().isBlank()) {
            location = f.getFileName() + (f.getLineNumber() != null && f.getLineNumber() > 0 ? ":" + f.getLineNumber() : "");
        }
        String sourceLabel = "AI".equals(f.getSource()) ? "AI Review" : "Static Analysis";
        Paragraph meta = new Paragraph(sourceLabel + (location.isBlank() ? "" : "   |   " + location), FONT_BODY_MUTED);
        meta.setSpacingBefore(2);
        cell.addElement(meta);

        if (f.getExplanation() != null && !f.getExplanation().isBlank()) {
            Paragraph why = new Paragraph();
            why.add(new Chunk("Why it matters:  ", FONT_LABEL_BOLD));
            why.add(new Chunk(f.getExplanation(), FONT_BODY));
            why.setSpacingBefore(5);
            why.setAlignment(Element.ALIGN_JUSTIFIED);
            cell.addElement(why);
        }

        if (f.getSuggestion() != null && !f.getSuggestion().isBlank()) {
            Paragraph suggestion = new Paragraph();
            suggestion.add(new Chunk("Recommended fix:  ", FONT_LABEL_BOLD));
            suggestion.add(new Chunk(f.getSuggestion(), FONT_BODY));
            suggestion.setSpacingBefore(3);
            suggestion.setAlignment(Element.ALIGN_JUSTIFIED);
            cell.addElement(suggestion);
        }

        wrapper.addCell(cell);
        return wrapper;
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------
    private Color severityColor(String severity) {
        if (severity == null) return INFO_COLOR;
        return switch (severity) {
            case "CRITICAL" -> CRITICAL_COLOR;
            case "HIGH" -> HIGH_COLOR;
            case "MEDIUM" -> MEDIUM_COLOR;
            case "LOW" -> LOW_COLOR;
            default -> INFO_COLOR;
        };
    }

    private Paragraph sectionHeading(String text) {
        Paragraph p = new Paragraph(text, FONT_SECTION);
        p.setSpacingBefore(4);
        p.setSpacingAfter(2);
        return p;
    }

    private Paragraph spacerParagraph(float height) {
        Paragraph p = new Paragraph(" ");
        p.setSpacingAfter(height);
        return p;
    }

    private PdfPTable sectionSpacer() {
        PdfPTable t = new PdfPTable(1);
        try { t.setWidthPercentage(100); } catch (Exception ignored) {}
        PdfPCell c = new PdfPCell();
        c.setFixedHeight(10);
        c.setBorder(Rectangle.NO_BORDER);
        t.addCell(c);
        return t;
    }

    /**
     * Builds a per-user brand line for the report header, e.g. a user named
     * "Arulkumar" gets "ARULKUMAR'S AI REVIEW ASSISTANT" instead of a fixed
     * app-wide name. Falls back to a generic label if no name is available.
     */
    private String buildBrandName(String userDisplayName) {
        if (userDisplayName == null || userDisplayName.isBlank()) {
            return "AI Review Assistant";
        }
        String firstName = userDisplayName.trim().split("\\s+")[0];
        String possessive = firstName.toLowerCase().endsWith("s") ? firstName + "'" : firstName + "'s";
        return possessive + " AI Review Assistant";
    }

    private int nz(Integer i) {
        return i == null ? 0 : i;
    }

    /** Adds a slim letterhead footer (brand + page number) to every page. */
    private static class LetterheadPageEvent extends PdfPageEventHelper {
        private final String brandName;

        LetterheadPageEvent(String brandName) {
            this.brandName = brandName;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            Font footerFont = new Font(Font.HELVETICA, 8, Font.NORMAL, MUTED);

            Phrase left = new Phrase("Confidential  —  " + brandName, footerFont);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, left,
                    document.left(), document.bottom() - 22, 0);

            Phrase right = new Phrase("Page " + writer.getPageNumber(), footerFont);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, right,
                    document.right(), document.bottom() - 22, 0);
        }
    }
}