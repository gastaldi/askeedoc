package io.github.gastaldi.askeedoc;

import io.github.gastaldi.askeedoc.ast.Document;
import io.github.gastaldi.askeedoc.converter.HtmlConverter;
import io.github.gastaldi.askeedoc.converter.PdfConverter;
import io.github.gastaldi.askeedoc.parser.Parser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The easiest AsciiDoc API for Java.
 * <p>
 * Parse AsciiDoc, traverse the DOM, and convert to HTML or PDF — all in one line.
 *
 * <pre>{@code
 * // Parse and convert to HTML:
 * String html = Askeedoc.toHtml("= Hello\n\nWorld");
 *
 * // Parse and convert to PDF:
 * Askeedoc.toPdf("= Hello\n\nWorld", Path.of("output.pdf"));
 *
 * // Parse and inspect the DOM:
 * Document doc = Askeedoc.parse("= Hello\n\nWorld");
 * doc.doctitle();   // "Hello"
 * doc.sections();   // list of sections
 * doc.toHtml();     // convert to HTML
 * }</pre>
 */
public final class Askeedoc {

    private Askeedoc() {}

    // ─── Parse ───────────────────────────────────────────────────────────

    /**
     * Parse an AsciiDoc string into a Document.
     */
    public static Document parse(String asciidoc) {
        return Parser.parse(asciidoc);
    }

    /**
     * Parse an AsciiDoc file into a Document.
     */
    public static Document parse(Path file) {
        try {
            String content = Files.readString(file);
            return parse(content);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read: " + file, e);
        }
    }

    // ─── Convert to HTML ─────────────────────────────────────────────────

    /**
     * Convert an AsciiDoc string to a standalone HTML document.
     */
    public static String toHtml(String asciidoc) {
        return parse(asciidoc).toHtml();
    }

    /**
     * Convert an AsciiDoc file to a standalone HTML document.
     */
    public static String toHtml(Path file) {
        return parse(file).toHtml();
    }

    /**
     * Convert an AsciiDoc string to an HTML body fragment (no html/head/body tags).
     */
    public static String toHtmlBody(String asciidoc) {
        return new HtmlConverter().standalone(false).convert(parse(asciidoc));
    }

    // ─── Convert to PDF ──────────────────────────────────────────────────

    /**
     * Convert an AsciiDoc string to a PDF file.
     */
    public static void toPdf(String asciidoc, Path outputPath) {
        try {
            parse(asciidoc).toPdf(outputPath);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write PDF: " + outputPath, e);
        }
    }

    /**
     * Convert an AsciiDoc file to a PDF file.
     */
    public static void toPdf(Path inputFile, Path outputPath) {
        try {
            parse(inputFile).toPdf(outputPath);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write PDF: " + outputPath, e);
        }
    }

    /**
     * Convert an AsciiDoc string to a PDF byte array.
     */
    public static byte[] toPdfBytes(String asciidoc) {
        return new PdfConverter().generate(parse(asciidoc));
    }
}
