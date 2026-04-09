package io.github.gastaldi.askeedoc;

import io.github.gastaldi.askeedoc.ast.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AskeedocTest {

    // ─── One-liner API ──────────────────────────────────────────────────

    @Test
    void toHtml_oneLiner() {
        String html = Askeedoc.toHtml("= Hello\n\nWorld");
        assertTrue(html.contains("<h1>Hello</h1>"));
        assertTrue(html.contains("<p>World</p>"));
        assertTrue(html.contains("<!DOCTYPE html>"));
    }

    @Test
    void toHtmlBody_noWrapper() {
        String html = Askeedoc.toHtmlBody("= Hello\n\nWorld");
        assertFalse(html.contains("<!DOCTYPE html>"));
        assertTrue(html.contains("<h1>Hello</h1>"));
    }

    @Test
    void toPdf_writesFile(@TempDir Path tmp) {
        Path pdf = tmp.resolve("test.pdf");
        Askeedoc.toPdf("= Hello\n\nWorld", pdf);
        assertTrue(Files.exists(pdf));
        assertTrue(pdf.toFile().length() > 0);
    }

    @Test
    void toPdfBytes_returnsBytes() {
        byte[] bytes = Askeedoc.toPdfBytes("= Hello\n\nWorld");
        assertNotNull(bytes);
        assertTrue(bytes.length > 0);
        // PDF header
        assertEquals('%', (char) bytes[0]);
        assertEquals('P', (char) bytes[1]);
        assertEquals('D', (char) bytes[2]);
        assertEquals('F', (char) bytes[3]);
    }

    @Test
    void parseFile(@TempDir Path tmp) throws IOException {
        Path adoc = tmp.resolve("test.adoc");
        Files.writeString(adoc, "= My Doc\n\nHello from file");
        Document doc = Askeedoc.parse(adoc);
        assertEquals("My Doc", doc.doctitle());
    }

    // ─── Document Header ────────────────────────────────────────────────

    @Test
    void parseDocumentTitle() {
        Document doc = Askeedoc.parse("= My Document Title");
        assertEquals("My Document Title", doc.doctitle());
    }

    @Test
    void parseDocumentTitleAndAuthor() {
        Document doc = Askeedoc.parse("= My Doc\nJohn Doe <john@example.com>");
        assertEquals("My Doc", doc.doctitle());
        assertNotNull(doc.author());
        assertEquals("John Doe", doc.author().fullName());
        assertEquals("John", doc.author().firstName());
        assertEquals("Doe", doc.author().lastName());
        assertEquals("john@example.com", doc.author().email());
    }

    @Test
    void parseHeaderAttributes() {
        Document doc = Askeedoc.parse("""
                = Title
                :toc:
                :source-highlighter: rouge
                :icons: font

                Content here
                """);
        assertEquals("", doc.headerAttr("toc"));
        assertEquals("rouge", doc.headerAttr("source-highlighter"));
        assertEquals("font", doc.headerAttr("icons"));
    }

    @Test
    void parseMultilineAttribute() {
        Document doc = Askeedoc.parse("""
                = Title
                :description: This is a long \\
                description value

                Content
                """);
        assertEquals("This is a long description value", doc.headerAttr("description"));
    }

    // ─── Sections ───────────────────────────────────────────────────────

    @Test
    void parseSections() {
        Document doc = Askeedoc.parse("""
                = Title

                == Section 1

                Content 1

                == Section 2

                Content 2
                """);
        List<Section> sections = doc.sections();
        assertEquals(2, sections.size());
        assertEquals("Section 1", sections.get(0).title());
        assertEquals("Section 2", sections.get(1).title());
        assertEquals(1, sections.get(0).level());
    }

    @Test
    void parseNestedSections() {
        Document doc = Askeedoc.parse("""
                = Title

                == Chapter 1

                === Section 1.1

                Content

                === Section 1.2

                Content

                == Chapter 2

                Content
                """);
        List<Section> topSections = doc.sections();
        assertEquals(2, topSections.size());
        List<Section> subSections = topSections.get(0).sections();
        assertEquals(2, subSections.size());
        assertEquals("Section 1.1", subSections.get(0).title());
        assertEquals(2, subSections.get(0).level());
    }

    @Test
    void sectionGeneratesId() {
        Document doc = Askeedoc.parse("= Title\n\n== My Section Title");
        Section section = doc.sections().get(0);
        assertEquals("_my_section_title", section.id());
    }

    // ─── Paragraphs ─────────────────────────────────────────────────────

    @Test
    void parseParagraph() {
        Document doc = Askeedoc.parse("This is a paragraph.");
        assertEquals(1, doc.blocks().size());
        assertEquals(Context.PARAGRAPH, doc.blocks().getFirst().context());
        assertEquals("This is a paragraph.", doc.blocks().getFirst().source());
    }

    @Test
    void parseMultipleParagraphs() {
        Document doc = Askeedoc.parse("Paragraph one.\n\nParagraph two.");
        assertEquals(2, doc.blocks().size());
    }

    @Test
    void parseParagraphWithTitle() {
        Document doc = Askeedoc.parse(".My Title\nParagraph text.");
        StructuralNode block = doc.blocks().getFirst();
        assertEquals("My Title", block.title());
    }

    // ─── Delimited Blocks ───────────────────────────────────────────────

    @Test
    void parseListingBlock() {
        Document doc = Askeedoc.parse("""
                ----
                puts "hello"
                ----
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.LISTING, block.context());
        assertEquals("puts \"hello\"", block.source());
    }

    @Test
    void parseSourceBlock() {
        Document doc = Askeedoc.parse("""
                [source,java]
                ----
                System.out.println("hello");
                ----
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.LISTING, block.context());
        assertEquals("source", block.style());
        assertEquals("java", block.attr("language"));
    }

    @Test
    void parseFencedCodeBlock() {
        Document doc = Askeedoc.parse("""
                ```
                code here
                ```
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.LISTING, block.context());
    }

    @Test
    void parseLiteralBlock() {
        Document doc = Askeedoc.parse("""
                ....
                literal text
                ....
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.LITERAL, block.context());
    }

    @Test
    void parseSidebarBlock() {
        Document doc = Askeedoc.parse("""
                ****
                Sidebar content
                ****
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.SIDEBAR, block.context());
    }

    @Test
    void parseExampleBlock() {
        Document doc = Askeedoc.parse("""
                ====
                Example content
                ====
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.EXAMPLE, block.context());
    }

    @Test
    void parseQuoteBlock() {
        Document doc = Askeedoc.parse("""
                [quote,Author Name,Book Title]
                ____
                To be or not to be.
                ____
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.QUOTE, block.context());
        assertEquals("Author Name", block.attr("attribution"));
        assertEquals("Book Title", block.attr("citetitle"));
    }

    @Test
    void parsePassthroughBlock() {
        Document doc = Askeedoc.parse("""
                ++++
                <div>raw html</div>
                ++++
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.PASS, block.context());
        assertEquals("<div>raw html</div>", block.source());
    }

    // ─── Admonitions ────────────────────────────────────────────────────

    @Test
    void parseAdmonitionParagraph() {
        Document doc = Askeedoc.parse("NOTE: This is important.");
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.ADMONITION, block.context());
        assertEquals("NOTE", block.style());
    }

    @Test
    void parseAdmonitionBlock() {
        Document doc = Askeedoc.parse("""
                [WARNING]
                ====
                Be careful!
                ====
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.ADMONITION, block.context());
        assertEquals("WARNING", block.style());
    }

    // ─── Lists ──────────────────────────────────────────────────────────

    @Test
    void parseUnorderedList() {
        Document doc = Askeedoc.parse("""
                * Item 1
                * Item 2
                * Item 3
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.ULIST, block.context());
        assertTrue(block instanceof ListBlock);
        assertEquals(3, block.blocks().size());
        ListItem item = (ListItem) block.blocks().getFirst();
        assertEquals("Item 1", item.text());
    }

    @Test
    void parseOrderedList() {
        Document doc = Askeedoc.parse("""
                . First
                . Second
                . Third
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.OLIST, block.context());
        assertEquals(3, block.blocks().size());
    }

    @Test
    void parseNestedList() {
        Document doc = Askeedoc.parse("""
                * Item 1
                ** Nested 1
                ** Nested 2
                * Item 2
                """);
        ListBlock list = (ListBlock) doc.blocks().getFirst();
        assertEquals(2, list.blocks().size());
        ListItem item1 = (ListItem) list.blocks().getFirst();
        assertEquals("Item 1", item1.text());
        // Nested list is a child of item1
        assertTrue(item1.hasBlocks());
    }

    @Test
    void parseDescriptionList() {
        Document doc = Askeedoc.parse("""
                Term 1:: Description 1
                Term 2:: Description 2
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.DLIST, block.context());
        assertEquals(2, block.blocks().size());
    }

    @Test
    void parseDashUnorderedList() {
        Document doc = Askeedoc.parse("""
                - Item A
                - Item B
                """);
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.ULIST, block.context());
        assertEquals(2, block.blocks().size());
    }

    // ─── Tables ─────────────────────────────────────────────────────────

    @Test
    void parseSimpleTable() {
        Document doc = Askeedoc.parse("""
                |===
                | Header 1 | Header 2

                | Cell 1 | Cell 2
                | Cell 3 | Cell 4
                |===
                """);
        Table table = doc.findFirst(Table.class).orElseThrow();
        assertTrue(table.hasHeader());
        assertEquals(2, table.columns().size());
        assertEquals(2, table.body().size());
    }

    // ─── Block Attributes ───────────────────────────────────────────────

    @Test
    void parseBlockId() {
        Document doc = Askeedoc.parse("""
                [#my-block]
                Paragraph with an ID.
                """);
        assertEquals("my-block", doc.blocks().getFirst().id());
    }

    @Test
    void parseBlockRole() {
        Document doc = Askeedoc.parse("""
                [.lead]
                A lead paragraph.
                """);
        assertTrue(doc.blocks().getFirst().roles().contains("lead"));
    }

    @Test
    void parseBlockTitle() {
        Document doc = Askeedoc.parse("""
                .A titled block
                ----
                code
                ----
                """);
        assertEquals("A titled block", doc.blocks().getFirst().title());
    }

    @Test
    void parseBlockAnchor() {
        Document doc = Askeedoc.parse("""
                [[my-anchor]]
                Paragraph with anchor.
                """);
        assertEquals("my-anchor", doc.blocks().getFirst().id());
    }

    // ─── Special Blocks ─────────────────────────────────────────────────

    @Test
    void parseThematicBreak() {
        Document doc = Askeedoc.parse("'''");
        assertEquals(Context.THEMATIC_BREAK, doc.blocks().getFirst().context());
    }

    @Test
    void parsePageBreak() {
        Document doc = Askeedoc.parse("<<<");
        assertEquals(Context.PAGE_BREAK, doc.blocks().getFirst().context());
    }

    @Test
    void parseBlockImage() {
        Document doc = Askeedoc.parse("image::sunset.jpg[Sunset,300,200]");
        StructuralNode block = doc.blocks().getFirst();
        assertEquals(Context.IMAGE, block.context());
        assertEquals("sunset.jpg", block.attr("target"));
        assertEquals("Sunset", block.attr("alt"));
        assertEquals("300", block.attr("width"));
        assertEquals("200", block.attr("height"));
    }

    // ─── Comment Handling ───────────────────────────────────────────────

    @Test
    void singleLineCommentsAreSkipped() {
        Document doc = Askeedoc.parse("""
                // This is a comment
                Visible paragraph.
                """);
        assertEquals(1, doc.blocks().size());
        assertEquals("Visible paragraph.", doc.blocks().getFirst().source());
    }

    @Test
    void commentBlocksAreSkipped() {
        Document doc = Askeedoc.parse("""
                ////
                This is a
                block comment
                ////

                Visible paragraph.
                """);
        assertEquals(1, doc.blocks().size());
    }

    // ─── Inline Formatting (in HTML output) ─────────────────────────────

    @Test
    void boldFormatting() {
        String html = Askeedoc.toHtml("This is *bold* text.");
        assertTrue(html.contains("<strong>bold</strong>"));
    }

    @Test
    void italicFormatting() {
        String html = Askeedoc.toHtml("This is _italic_ text.");
        assertTrue(html.contains("<em>italic</em>"));
    }

    @Test
    void monospaceFormatting() {
        String html = Askeedoc.toHtml("This is `monospace` text.");
        assertTrue(html.contains("<code>monospace</code>"));
    }

    @Test
    void unconstrainedBold() {
        String html = Askeedoc.toHtml("This is**bold**text.");
        assertTrue(html.contains("<strong>bold</strong>"));
    }

    @Test
    void superscript() {
        String html = Askeedoc.toHtml("E=mc^2^");
        assertTrue(html.contains("<sup>2</sup>"));
    }

    @Test
    void subscript() {
        String html = Askeedoc.toHtml("H~2~O");
        assertTrue(html.contains("<sub>2</sub>"));
    }

    @Test
    void highlightMark() {
        String html = Askeedoc.toHtml("This is #highlighted# text.");
        assertTrue(html.contains("<mark>highlighted</mark>"));
    }

    // ─── Inline Links and Macros ────────────────────────────────────────

    @Test
    void crossReference() {
        String html = Askeedoc.toHtml("See <<my-section,My Section>>.");
        assertTrue(html.contains("<a href=\"#my-section\">My Section</a>"));
    }

    @Test
    void linkMacro() {
        String html = Askeedoc.toHtml("Visit link:https://example.com[Example].");
        assertTrue(html.contains("<a href=\"https://example.com\">Example</a>"));
    }

    @Test
    void inlineImage() {
        String html = Askeedoc.toHtml("Click image:star.png[Star] to favorite.");
        assertTrue(html.contains("<img src=\"star.png\" alt=\"Star\">"));
    }

    // ─── Attribute References ───────────────────────────────────────────

    @Test
    void attributeReference() {
        String html = Askeedoc.toHtml("""
                = Title
                :product: AskeeDoc

                Welcome to {product}.
                """);
        assertTrue(html.contains("Welcome to AskeeDoc."));
    }

    // ─── DOM Navigation ─────────────────────────────────────────────────

    @Test
    void findAll() {
        Document doc = Askeedoc.parse("""
                = Title

                == Section 1

                Paragraph 1

                == Section 2

                Paragraph 2

                === Subsection 2.1

                Paragraph 3
                """);
        List<Section> allSections = doc.findAll(Section.class);
        assertEquals(3, allSections.size());
    }

    @Test
    void findFirst() {
        Document doc = Askeedoc.parse("""
                Some text

                ----
                code
                ----

                More text
                """);
        assertTrue(doc.findFirst(Block.class).isPresent());
    }

    @Test
    void streamBlocks() {
        Document doc = Askeedoc.parse("""
                = Title

                == Section 1

                Para 1

                Para 2

                == Section 2

                Para 3
                """);
        long paragraphCount = doc.stream()
                .filter(b -> b.context() == Context.PARAGRAPH)
                .count();
        assertEquals(3, paragraphCount);
    }

    // ─── Block Masquerading ─────────────────────────────────────────────

    @Test
    void listingMasqueradeLiteral() {
        Document doc = Askeedoc.parse("""
                [listing]
                ....
                code here
                ....
                """);
        assertEquals(Context.LISTING, doc.blocks().getFirst().context());
    }

    @Test
    void verseMasqueradeQuote() {
        Document doc = Askeedoc.parse("""
                [verse]
                ____
                Roses are red,
                violets are blue.
                ____
                """);
        assertEquals(Context.VERSE, doc.blocks().getFirst().context());
    }

    // ─── Open Block ─────────────────────────────────────────────────────

    @Test
    void parseOpenBlock() {
        Document doc = Askeedoc.parse("""
                --
                Open block content.
                --
                """);
        assertEquals(Context.OPEN, doc.blocks().getFirst().context());
    }

    // ─── HTML Converter ─────────────────────────────────────────────────

    @Test
    void htmlContainsDoctype() {
        String html = Askeedoc.toHtml("Hello");
        assertTrue(html.startsWith("<!DOCTYPE html>"));
    }

    @Test
    void htmlContainsStylesheet() {
        String html = Askeedoc.toHtml("Hello");
        assertTrue(html.contains("<style>"));
    }

    @Test
    void htmlListingBlockHasPreCode() {
        String html = Askeedoc.toHtml("""
                [source,java]
                ----
                int x = 1;
                ----
                """);
        assertTrue(html.contains("<pre class=\"highlight\"><code"));
        assertTrue(html.contains("language-java"));
    }

    @Test
    void htmlAdmonitionRendersLabel() {
        String html = Askeedoc.toHtml("TIP: Use askeedoc!");
        assertTrue(html.contains("TIP"));
        assertTrue(html.contains("admonitionblock"));
    }

    @Test
    void htmlTableRendersCorrectly() {
        String html = Askeedoc.toHtml("""
                |===
                | Name | Age

                | Alice | 30
                | Bob | 25
                |===
                """);
        assertTrue(html.contains("<table"));
        assertTrue(html.contains("<th"));
        assertTrue(html.contains("Alice"));
    }

    @Test
    void htmlQuoteBlockRendersAttribution() {
        String html = Askeedoc.toHtml("""
                [quote,Albert Einstein]
                ____
                Imagination is more important than knowledge.
                ____
                """);
        assertTrue(html.contains("<blockquote>"));
        assertTrue(html.contains("Albert Einstein"));
    }

    @Test
    void htmlImageBlockRendersImg() {
        String html = Askeedoc.toHtml("image::photo.jpg[My Photo,640,480]");
        assertTrue(html.contains("<img src=\"photo.jpg\""));
        assertTrue(html.contains("alt=\"My Photo\""));
        assertTrue(html.contains("width=\"640\""));
    }

    @Test
    void htmlThematicBreakRendersHr() {
        String html = Askeedoc.toHtml("Before\n\n'''\n\nAfter");
        assertTrue(html.contains("<hr>"));
    }

    @Test
    void htmlSidebarRendersCorrectly() {
        String html = Askeedoc.toHtml("""
                ****
                Sidebar content here.
                ****
                """);
        assertTrue(html.contains("sidebarblock"));
    }

    @Test
    void htmlDescriptionListRendersCorrectly() {
        String html = Askeedoc.toHtml("""
                CPU:: The brain of the computer.
                RAM:: Short-term memory.
                """);
        assertTrue(html.contains("<dl>"));
        assertTrue(html.contains("<dt>"));
        assertTrue(html.contains("CPU"));
    }

    // ─── PDF Converter ──────────────────────────────────────────────────

    @Test
    void pdfWithSections(@TempDir Path tmp) {
        Path pdf = tmp.resolve("sections.pdf");
        Askeedoc.toPdf("""
                = My Document
                Author Name

                == Introduction

                This is the introduction.

                == Main Content

                Here is some content.

                === Subsection

                More details here.
                """, pdf);
        assertTrue(Files.exists(pdf));
        assertTrue(pdf.toFile().length() > 100);
    }

    @Test
    void pdfWithCodeBlock(@TempDir Path tmp) {
        Path pdf = tmp.resolve("code.pdf");
        Askeedoc.toPdf("""
                = Code Examples

                [source,java]
                ----
                public class Hello {
                    public static void main(String[] args) {
                        System.out.println("Hello!");
                    }
                }
                ----
                """, pdf);
        assertTrue(Files.exists(pdf));
    }

    @Test
    void pdfWithTable(@TempDir Path tmp) {
        Path pdf = tmp.resolve("table.pdf");
        Askeedoc.toPdf("""
                = Table Example

                |===
                | Name | Value

                | Alpha | 1
                | Beta | 2
                |===
                """, pdf);
        assertTrue(Files.exists(pdf));
    }

    @Test
    void pdfWithLists(@TempDir Path tmp) {
        Path pdf = tmp.resolve("lists.pdf");
        Askeedoc.toPdf("""
                = Lists

                * Item 1
                * Item 2
                * Item 3

                . First
                . Second
                . Third
                """, pdf);
        assertTrue(Files.exists(pdf));
    }

    // ─── Edge Cases ─────────────────────────────────────────────────────

    @Test
    void emptyDocument() {
        Document doc = Askeedoc.parse("");
        assertNull(doc.doctitle());
        assertTrue(doc.blocks().isEmpty());
    }

    @Test
    void documentWithOnlyTitle() {
        Document doc = Askeedoc.parse("= Just a Title");
        assertEquals("Just a Title", doc.doctitle());
        assertTrue(doc.blocks().isEmpty());
    }

    @Test
    void indentedLiteralParagraph() {
        Document doc = Askeedoc.parse("  indented text");
        assertEquals(Context.LITERAL, doc.blocks().getFirst().context());
    }

    @Test
    void literalBlockPreservesContent() {
        Document doc = Askeedoc.parse("""
                ....
                line 1
                  line 2
                line 3
                ....
                """);
        String source = doc.blocks().getFirst().source();
        assertTrue(source.contains("  line 2"));
    }

    @Test
    void nestedDelimitedBlocks() {
        Document doc = Askeedoc.parse("""
                ====
                Example with listing:

                ----
                code
                ----
                ====
                """);
        StructuralNode example = doc.blocks().getFirst();
        assertEquals(Context.EXAMPLE, example.context());
        assertTrue(example.hasBlocks());
    }
}
