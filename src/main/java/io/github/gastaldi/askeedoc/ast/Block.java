package io.github.gastaldi.askeedoc.ast;

/**
 * A generic block in the document. The type is determined by its {@link Context}
 * (e.g., PARAGRAPH, LISTING, LITERAL, EXAMPLE, SIDEBAR, ADMONITION, etc.).
 */
public class Block extends StructuralNode {

    public Block(Context context, ContentModel contentModel) {
        super(context, contentModel);
    }

    /** Create a paragraph block. */
    public static Block paragraph(String... lines) {
        Block block = new Block(Context.PARAGRAPH, ContentModel.SIMPLE);
        block.setSourceLines(java.util.List.of(lines));
        return block;
    }

    /** Create a listing (code) block. */
    public static Block listing(String... lines) {
        Block block = new Block(Context.LISTING, ContentModel.VERBATIM);
        block.setSourceLines(java.util.List.of(lines));
        return block;
    }

    /** Create a literal block. */
    public static Block literal(String... lines) {
        Block block = new Block(Context.LITERAL, ContentModel.VERBATIM);
        block.setSourceLines(java.util.List.of(lines));
        return block;
    }

    /** Create an admonition block. */
    public static Block admonition(String label, String... lines) {
        Block block = new Block(Context.ADMONITION, ContentModel.SIMPLE);
        block.setStyle(label);
        block.attributes().put("name", label.toLowerCase());
        block.setSourceLines(java.util.List.of(lines));
        return block;
    }

    /** Create a thematic break. */
    public static Block thematicBreak() {
        return new Block(Context.THEMATIC_BREAK, ContentModel.EMPTY);
    }

    /** Create a page break. */
    public static Block pageBreak() {
        return new Block(Context.PAGE_BREAK, ContentModel.EMPTY);
    }
}
