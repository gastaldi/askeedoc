package io.github.gastaldi.askeedoc.ast;

import io.github.gastaldi.askeedoc.converter.HtmlConverter;
import io.github.gastaldi.askeedoc.converter.PdfConverter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/**
 * The root node of a parsed AsciiDoc document.
 */
public class Document extends StructuralNode {

    private final Map<String, String> headerAttributes = new LinkedHashMap<>();
    private Author author;

    public Document() {
        super(Context.DOCUMENT, ContentModel.COMPOUND);
    }

    /** The document title (level-0 heading). */
    public String doctitle() {
        return title();
    }

    /** The document author, if declared. */
    public Author author() {
        return author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }

    /** Document header attributes. */
    public Map<String, String> headerAttributes() {
        return headerAttributes;
    }

    /** Get a header attribute value. */
    public String headerAttr(String name) {
        return headerAttributes.get(name);
    }

    /** Convert this document to HTML. */
    public String toHtml() {
        return new HtmlConverter().convert(this);
    }

    /** Convert this document to a PDF file. */
    public void toPdf(Path outputPath) throws IOException {
        new PdfConverter().convert(this, outputPath);
    }

    /**
     * Represents a document author.
     */
    public record Author(String fullName, String firstName, String lastName, String email) {
        public Author(String fullName, String email) {
            this(fullName, extractFirst(fullName), extractLast(fullName), email);
        }

        private static String extractFirst(String fullName) {
            if (fullName == null) return null;
            int space = fullName.indexOf(' ');
            return space > 0 ? fullName.substring(0, space) : fullName;
        }

        private static String extractLast(String fullName) {
            if (fullName == null) return null;
            int space = fullName.lastIndexOf(' ');
            return space > 0 ? fullName.substring(space + 1) : null;
        }
    }
}
