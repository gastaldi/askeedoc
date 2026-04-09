package io.github.gastaldi.askeedoc.ast;

/**
 * Determines what kind of content a block can contain and how it is processed.
 */
public enum ContentModel {
    /** May only contain other blocks (e.g., sections, open blocks). */
    COMPOUND,
    /** Contiguous lines of paragraph text, subject to normal substitutions. */
    SIMPLE,
    /** Verbatim text displayed as-is, subject to verbatim substitutions. */
    VERBATIM,
    /** Unprocessed content passed directly to output with no substitutions. */
    RAW,
    /** No content (e.g., image, thematic break). */
    EMPTY,
    /** Special model reserved for tables. */
    TABLE
}
