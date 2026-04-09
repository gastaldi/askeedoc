package io.github.gastaldi.askeedoc.converter;

import io.github.gastaldi.askeedoc.ast.Document;

/**
 * Converts a parsed AsciiDoc document to an output format.
 */
public interface Converter<T> {

    /**
     * Convert the document to the target format.
     */
    T convert(Document document);
}
