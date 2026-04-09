package io.github.gastaldi.askeedoc.ast;

/**
 * Identifies the type of a block in the AsciiDoc document model.
 */
public enum Context {
    DOCUMENT,
    SECTION,
    PREAMBLE,
    PARAGRAPH,
    LISTING,
    LITERAL,
    EXAMPLE,
    QUOTE,
    VERSE,
    SIDEBAR,
    ADMONITION,
    OPEN,
    PASS,
    ULIST,
    OLIST,
    DLIST,
    COLIST,
    LIST_ITEM,
    TABLE,
    TABLE_CELL,
    IMAGE,
    AUDIO,
    VIDEO,
    THEMATIC_BREAK,
    PAGE_BREAK,
    FLOATING_TITLE,
    TOC
}
