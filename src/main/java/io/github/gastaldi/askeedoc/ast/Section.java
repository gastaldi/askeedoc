package io.github.gastaldi.askeedoc.ast;

/**
 * A section in the document hierarchy. Sections have a level (1-5)
 * and may contain other blocks and nested sections.
 */
public class Section extends StructuralNode {

    private int index;
    private String sectname;
    private boolean numbered;

    public Section(int level) {
        super(Context.SECTION, ContentModel.COMPOUND);
        setLevel(level);
        this.sectname = level == 0 ? "header" : "section";
    }

    /** Position among sibling sections (0-based). */
    public int index() {
        return index;
    }

    public void setIndex(int index) {
        this.index = index;
    }

    /** Section type name (e.g., "section", "chapter", "appendix"). */
    public String sectname() {
        return sectname;
    }

    public void setSectname(String sectname) {
        this.sectname = sectname;
    }

    /** Whether this section is automatically numbered. */
    public boolean isNumbered() {
        return numbered;
    }

    public void setNumbered(boolean numbered) {
        this.numbered = numbered;
    }
}
