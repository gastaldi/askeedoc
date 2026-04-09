package io.github.gastaldi.askeedoc.converter;

import io.github.gastaldi.askeedoc.ast.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Converts a parsed AsciiDoc document to PDF.
 * <p>
 * This is a standalone PDF generator with no external dependencies.
 * It produces clean, readable PDFs with basic formatting.
 */
public class PdfConverter {

    private static final float PAGE_WIDTH = 595.28f; // A4
    private static final float PAGE_HEIGHT = 841.89f;
    private static final float MARGIN = 72f; // 1 inch
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float LINE_HEIGHT = 14f;
    private static final float FONT_SIZE = 11f;
    private static final float TITLE_SIZE = 24f;
    private static final float H1_SIZE = 20f;
    private static final float H2_SIZE = 17f;
    private static final float H3_SIZE = 14f;
    private static final float H4_SIZE = 12f;
    private static final float CODE_SIZE = 10f;

    private final List<PdfObject> objects = new ArrayList<>();
    private final List<Integer> pageObjectIds = new ArrayList<>();
    private int nextObjId = 1;

    // Current page state
    private StringBuilder currentPageContent;
    private float cursorY;
    private int pagesObjId;
    private int fontHelveticaId;
    private int fontCourierId;
    private int fontHelveticaBoldId;
    private int fontHelveticaItalicId;

    public void convert(Document document, Path outputPath) throws IOException {
        byte[] pdfBytes = generate(document);
        Files.write(outputPath, pdfBytes);
    }

    public byte[] generate(Document document) {
        objects.clear();
        pageObjectIds.clear();
        nextObjId = 1;

        // Reserve object IDs for catalog and pages
        int catalogId = allocId();
        pagesObjId = allocId();

        // Create fonts
        fontHelveticaId = allocId();
        fontCourierId = allocId();
        fontHelveticaBoldId = allocId();
        fontHelveticaItalicId = allocId();

        addObject(fontHelveticaId, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
        addObject(fontCourierId, "<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>");
        addObject(fontHelveticaBoldId, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");
        addObject(fontHelveticaItalicId, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Oblique /Encoding /WinAnsiEncoding >>");

        // Start first page
        startNewPage();

        // Render document title
        if (document.doctitle() != null) {
            renderText(stripInline(document.doctitle()), TITLE_SIZE, "F3", true);
            cursorY -= 6;

            if (document.author() != null) {
                renderText(stripInline(document.author().fullName()), FONT_SIZE, "F1", false);
                cursorY -= 4;
            }
            cursorY -= LINE_HEIGHT;
        }

        // Render blocks
        for (StructuralNode block : document.blocks()) {
            renderBlock(block, 0);
        }

        // Finalize last page
        finalizePage();

        // Build pages object
        StringBuilder pagesKids = new StringBuilder("<< /Type /Pages /Kids [");
        for (int pid : pageObjectIds) {
            pagesKids.append(pid).append(" 0 R ");
        }
        pagesKids.append("] /Count ").append(pageObjectIds.size()).append(" >>");
        addObject(pagesObjId, pagesKids.toString());

        // Build catalog
        addObject(catalogId, "<< /Type /Catalog /Pages " + pagesObjId + " 0 R >>");

        // Write PDF
        return writePdf(catalogId);
    }

    private void renderBlock(StructuralNode block, int indent) {
        switch (block.context()) {
            case SECTION -> renderSection((Section) block);
            case PARAGRAPH -> renderParagraph(block, indent);
            case LISTING, LITERAL -> renderCodeBlock(block, indent);
            case ADMONITION -> renderAdmonition(block, indent);
            case QUOTE -> renderQuote(block, indent);
            case ULIST -> renderUnorderedList((ListBlock) block, indent);
            case OLIST -> renderOrderedList((ListBlock) block, indent);
            case DLIST -> renderDescriptionList((ListBlock) block, indent);
            case TABLE -> renderTable((Table) block);
            case THEMATIC_BREAK -> renderThematicBreak();
            case PAGE_BREAK -> {
                finalizePage();
                startNewPage();
            }
            case SIDEBAR -> renderSidebar(block, indent);
            case EXAMPLE -> renderExample(block, indent);
            case IMAGE -> renderImagePlaceholder(block);
            case VERSE -> renderVerse(block, indent);
            default -> {
                // Compound blocks: render children
                for (StructuralNode child : block.blocks()) {
                    renderBlock(child, indent);
                }
            }
        }
    }

    private void renderSection(Section section) {
        ensureSpace(LINE_HEIGHT * 3);
        cursorY -= LINE_HEIGHT;

        float fontSize = switch (section.level()) {
            case 1 -> H1_SIZE;
            case 2 -> H2_SIZE;
            case 3 -> H3_SIZE;
            default -> H4_SIZE;
        };

        renderText(stripInline(section.title()), fontSize, "F3", true);
        cursorY -= 4;

        for (StructuralNode child : section.blocks()) {
            renderBlock(child, 0);
        }
    }

    private void renderParagraph(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 2);
        String text = stripInline(block.source());
        if (block.title() != null) {
            renderText(stripInline(block.title()), FONT_SIZE, "F3", false);
        }
        renderWrappedText(text, FONT_SIZE, "F1", MARGIN + indent * 20);
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderCodeBlock(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 3);

        if (block.title() != null) {
            renderText(stripInline(block.title()), FONT_SIZE, "F3", false);
        }

        // Draw background rectangle
        float x = MARGIN + indent * 20;
        float bgWidth = CONTENT_WIDTH - indent * 20;

        String[] lines = block.source().split("\n");
        float blockHeight = lines.length * (LINE_HEIGHT) + 12;

        ensureSpace(blockHeight + 10);

        // Gray background
        currentPageContent.append(String.format("%.2f %.2f %.2f rg ", 0.96f, 0.97f, 0.98f));
        currentPageContent.append(String.format("%.2f %.2f %.2f %.2f re f ", x - 4, cursorY - blockHeight + LINE_HEIGHT - 4, bgWidth + 8, blockHeight + 4));
        currentPageContent.append("0 0 0 rg "); // Reset to black

        for (String line : lines) {
            renderTextAt(escapePdf(line), CODE_SIZE, "F2", x + 4, cursorY);
            cursorY -= LINE_HEIGHT;
        }
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderAdmonition(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 3);
        String label = block.style() != null ? block.style() : "NOTE";
        String prefix = label + ": ";

        if (block.title() != null) {
            renderText(stripInline(block.title()), FONT_SIZE, "F3", false);
        }

        // Render label in bold
        renderTextAt(escapePdf(prefix), FONT_SIZE, "F3", MARGIN + indent * 20, cursorY);
        float labelWidth = estimateTextWidth(prefix, FONT_SIZE) + 4;

        // Render content
        if (block.contentModel() == ContentModel.COMPOUND) {
            cursorY -= LINE_HEIGHT;
            for (StructuralNode child : block.blocks()) {
                renderBlock(child, indent + 1);
            }
        } else {
            String text = stripInline(block.source());
            renderWrappedText(text, FONT_SIZE, "F1", MARGIN + indent * 20 + labelWidth);
        }
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderQuote(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 2);

        // Draw left border line
        float x = MARGIN + indent * 20 + 8;
        float startY = cursorY;

        // Save position, render content, then draw line
        if (block.contentModel() == ContentModel.COMPOUND) {
            for (StructuralNode child : block.blocks()) {
                renderBlock(child, indent + 2);
            }
        } else {
            renderWrappedText(stripInline(block.source()), FONT_SIZE, "F4", MARGIN + indent * 20 + 20);
        }

        String attribution = block.attr("attribution");
        if (attribution != null) {
            cursorY -= 4;
            renderTextAt(escapePdf("-- " + attribution), FONT_SIZE, "F4", MARGIN + indent * 20 + 20, cursorY);
            cursorY -= LINE_HEIGHT;
        }

        // Draw quote bar
        currentPageContent.append(String.format("0.8 0.8 0.8 rg %.2f %.2f 3 %.2f re f 0 0 0 rg ",
                MARGIN + indent * 20, cursorY, startY - cursorY));

        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderVerse(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 2);
        for (String line : block.sourceLines()) {
            renderWrappedText(stripInline(line), FONT_SIZE, "F4", MARGIN + indent * 20 + 20);
        }
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderUnorderedList(ListBlock list, int indent) {
        if (list.title() != null) {
            renderText(stripInline(list.title()), FONT_SIZE, "F3", false);
        }
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                ensureSpace(LINE_HEIGHT * 2);
                float x = MARGIN + indent * 20 + 12;
                // Bullet
                currentPageContent.append(String.format("BT /F1 %.0f Tf %.2f %.2f Td (%s) Tj ET ",
                        FONT_SIZE, x, cursorY, "\\267")); // middle dot
                renderWrappedText(stripInline(li.text()), FONT_SIZE, "F1", x + 14);
                // Render nested blocks
                for (StructuralNode child : li.blocks()) {
                    renderBlock(child, indent + 1);
                }
            }
        }
    }

    private void renderOrderedList(ListBlock list, int indent) {
        if (list.title() != null) {
            renderText(stripInline(list.title()), FONT_SIZE, "F3", false);
        }
        int number = 1;
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                ensureSpace(LINE_HEIGHT * 2);
                float x = MARGIN + indent * 20 + 12;
                String prefix = number + ".";
                currentPageContent.append(String.format("BT /F1 %.0f Tf %.2f %.2f Td (%s) Tj ET ",
                        FONT_SIZE, x, cursorY, escapePdf(prefix)));
                renderWrappedText(stripInline(li.text()), FONT_SIZE, "F1", x + 20);
                for (StructuralNode child : li.blocks()) {
                    renderBlock(child, indent + 1);
                }
                number++;
            }
        }
    }

    private void renderDescriptionList(ListBlock list, int indent) {
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                for (String term : li.terms()) {
                    ensureSpace(LINE_HEIGHT * 2);
                    renderText(stripInline(term), FONT_SIZE, "F3", false);
                }
                if (li.hasText()) {
                    renderWrappedText(stripInline(li.text()), FONT_SIZE, "F1", MARGIN + indent * 20 + 20);
                }
                for (StructuralNode child : li.blocks()) {
                    renderBlock(child, indent + 1);
                }
            }
        }
    }

    private void renderTable(Table table) {
        ensureSpace(LINE_HEIGHT * 3);

        if (table.title() != null) {
            renderText(stripInline(table.title()), FONT_SIZE, "F3", false);
            cursorY -= 4;
        }

        int colCount = table.columns().size();
        if (colCount == 0) return;
        float colWidth = CONTENT_WIDTH / colCount;

        // Header
        if (table.hasHeader()) {
            for (Table.Row row : table.header()) {
                ensureSpace(LINE_HEIGHT * 2);
                // Header background
                currentPageContent.append(String.format("0.96 0.97 0.98 rg %.2f %.2f %.2f %.2f re f 0 0 0 rg ",
                        MARGIN, cursorY - 4, CONTENT_WIDTH, LINE_HEIGHT + 4));
                for (int i = 0; i < row.cells().size(); i++) {
                    float x = MARGIN + i * colWidth + 4;
                    String text = row.cells().get(i).text();
                    renderTextAt(escapePdf(stripInline(text != null ? text : "")), FONT_SIZE, "F3", x, cursorY);
                }
                cursorY -= LINE_HEIGHT + 4;
                // Draw line under header
                currentPageContent.append(String.format("0.8 0.8 0.8 RG 1 w %.2f %.2f m %.2f %.2f l S 0 0 0 RG ",
                        MARGIN, cursorY + 2, MARGIN + CONTENT_WIDTH, cursorY + 2));
            }
        }

        // Body
        for (Table.Row row : table.body()) {
            ensureSpace(LINE_HEIGHT * 2);
            for (int i = 0; i < row.cells().size(); i++) {
                float x = MARGIN + i * colWidth + 4;
                String text = row.cells().get(i).text();
                renderTextAt(escapePdf(stripInline(text != null ? text : "")), FONT_SIZE, "F1", x, cursorY);
            }
            cursorY -= LINE_HEIGHT + 2;
            // Draw line
            currentPageContent.append(String.format("0.9 0.9 0.9 RG 0.5 w %.2f %.2f m %.2f %.2f l S 0 0 0 RG ",
                    MARGIN, cursorY + 2, MARGIN + CONTENT_WIDTH, cursorY + 2));
        }

        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderThematicBreak() {
        ensureSpace(LINE_HEIGHT * 2);
        cursorY -= LINE_HEIGHT * 0.5f;
        currentPageContent.append(String.format("0.7 0.7 0.7 RG 1 w %.2f %.2f m %.2f %.2f l S 0 0 0 RG ",
                MARGIN, cursorY + LINE_HEIGHT * 0.5f, MARGIN + CONTENT_WIDTH, cursorY + LINE_HEIGHT * 0.5f));
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderSidebar(StructuralNode block, int indent) {
        ensureSpace(LINE_HEIGHT * 3);
        // Just render with indentation
        if (block.title() != null) {
            renderText(stripInline(block.title()), FONT_SIZE, "F3", false);
        }
        for (StructuralNode child : block.blocks()) {
            renderBlock(child, indent + 1);
        }
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderExample(StructuralNode block, int indent) {
        if (block.title() != null) {
            renderText(stripInline(block.title()), FONT_SIZE, "F3", false);
        }
        for (StructuralNode child : block.blocks()) {
            renderBlock(child, indent + 1);
        }
        cursorY -= LINE_HEIGHT * 0.5f;
    }

    private void renderImagePlaceholder(StructuralNode block) {
        ensureSpace(LINE_HEIGHT * 3);
        String target = block.attr("target");
        if (target != null) {
            renderText("[Image: " + target + "]", FONT_SIZE, "F4", false);
        }
    }

    // --- Low-level PDF helpers ---

    private void renderText(String text, float fontSize, String font, boolean isBold) {
        ensureSpace(fontSize + 4);
        renderTextAt(escapePdf(text), fontSize, font, MARGIN, cursorY);
        cursorY -= fontSize + 4;
    }

    private void renderTextAt(String text, float fontSize, String font, float x, float y) {
        currentPageContent.append(String.format("BT /%s %.0f Tf %.2f %.2f Td (%s) Tj ET ",
                font, fontSize, x, y, text));
    }

    private void renderWrappedText(String text, float fontSize, String font, float leftMargin) {
        if (text == null || text.isEmpty()) {
            cursorY -= LINE_HEIGHT;
            return;
        }
        float maxWidth = PAGE_WIDTH - MARGIN - leftMargin;
        List<String> lines = wrapText(text, fontSize, maxWidth);
        for (String line : lines) {
            ensureSpace(LINE_HEIGHT);
            renderTextAt(escapePdf(line), fontSize, font, leftMargin, cursorY);
            cursorY -= LINE_HEIGHT;
        }
    }

    private List<String> wrapText(String text, float fontSize, float maxWidth) {
        List<String> result = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            if (line.isEmpty()) {
                line.append(word);
            } else {
                float testWidth = estimateTextWidth(line + " " + word, fontSize);
                if (testWidth > maxWidth) {
                    result.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line.append(" ").append(word);
                }
            }
        }
        if (!line.isEmpty()) {
            result.add(line.toString());
        }
        if (result.isEmpty()) {
            result.add("");
        }
        return result;
    }

    private float estimateTextWidth(String text, float fontSize) {
        // Approximate: average char width ~ 0.5 * fontSize for proportional, 0.6 for mono
        return text.length() * fontSize * 0.5f;
    }

    private void ensureSpace(float needed) {
        if (cursorY - needed < MARGIN) {
            finalizePage();
            startNewPage();
        }
    }

    private void startNewPage() {
        currentPageContent = new StringBuilder();
        cursorY = PAGE_HEIGHT - MARGIN;
    }

    private void finalizePage() {
        if (currentPageContent == null) return;

        String content = currentPageContent.toString();
        int streamId = allocId();
        byte[] streamBytes = content.getBytes(StandardCharsets.ISO_8859_1);
        addObject(streamId, "<< /Length " + streamBytes.length + " >>\nstream\n" + content + "\nendstream");

        int pageId = allocId();
        String pageDict = "<< /Type /Page /Parent " + pagesObjId + " 0 R " +
                "/MediaBox [0 0 " + PAGE_WIDTH + " " + PAGE_HEIGHT + "] " +
                "/Contents " + streamId + " 0 R " +
                "/Resources << /Font << " +
                "/F1 " + fontHelveticaId + " 0 R " +
                "/F2 " + fontCourierId + " 0 R " +
                "/F3 " + fontHelveticaBoldId + " 0 R " +
                "/F4 " + fontHelveticaItalicId + " 0 R " +
                ">> >> >>";
        addObject(pageId, pageDict);
        pageObjectIds.add(pageId);

        currentPageContent = null;
    }

    private int allocId() {
        return nextObjId++;
    }

    private void addObject(int id, String content) {
        objects.add(new PdfObject(id, content));
    }

    private byte[] writePdf(int catalogId) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintWriter out = new PrintWriter(new OutputStreamWriter(baos, StandardCharsets.ISO_8859_1));

        out.print("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n");

        // Sort objects by ID
        objects.sort(Comparator.comparingInt(o -> o.id));

        int[] offsets = new int[nextObjId];
        for (PdfObject obj : objects) {
            out.flush();
            offsets[obj.id] = baos.size();
            out.printf("%d 0 obj\n%s\nendobj\n", obj.id, obj.content);
        }

        // Cross-reference table
        out.flush();
        int xrefOffset = baos.size();
        out.printf("xref\n0 %d\n", nextObjId);
        out.print("0000000000 65535 f \n");
        for (int i = 1; i < nextObjId; i++) {
            out.printf("%010d 00000 n \n", offsets[i]);
        }

        out.printf("trailer\n<< /Size %d /Root %d 0 R >>\nstartxref\n%d\n%%%%EOF\n",
                nextObjId, catalogId, xrefOffset);

        out.flush();
        return baos.toByteArray();
    }

    private static String escapePdf(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)");
    }

    /**
     * Strip inline AsciiDoc formatting to produce plain text.
     */
    private static String stripInline(String text) {
        if (text == null) return "";
        // Remove common inline markers
        text = text.replaceAll("\\*\\*(.+?)\\*\\*", "$1");
        text = text.replaceAll("(?<=^|\\W)\\*(.+?)\\*(?=$|\\W)", "$1");
        text = text.replaceAll("__(.+?)__", "$1");
        text = text.replaceAll("(?<=^|\\W)_(.+?)_(?=$|\\W)", "$1");
        text = text.replaceAll("``(.+?)``", "$1");
        text = text.replaceAll("`(.+?)`", "$1");
        text = text.replaceAll("#(.+?)#", "$1");
        text = text.replaceAll("\\^(.+?)\\^", "$1");
        text = text.replaceAll("~(.+?)~", "$1");
        text = text.replaceAll("<<([^,>]+)(?:,([^>]+))?>>" , "$1");
        text = text.replaceAll("link:([^\\[]+)\\[([^\\]]*)\\]", "$2");
        text = text.replaceAll("image:([^:\\[]+)\\[([^\\]]*)\\]", "[$2]");
        return text;
    }

    private record PdfObject(int id, String content) {}
}
