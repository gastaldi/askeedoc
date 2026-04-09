package io.github.gastaldi.askeedoc.ast;

import java.util.List;

/**
 * An item in a list. For description lists, the item has both
 * terms and a description.
 */
public class ListItem extends StructuralNode {

    private String text;
    private String marker;
    private final java.util.List<String> terms = new java.util.ArrayList<>();

    public ListItem() {
        super(Context.LIST_ITEM, ContentModel.COMPOUND);
    }

    /** The inline text content of this list item. */
    public String text() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    /** The list marker (e.g., "*", "-", ".", "1."). */
    public String marker() {
        return marker;
    }

    public void setMarker(String marker) {
        this.marker = marker;
    }

    /** Terms for description list items. */
    public List<String> terms() {
        return terms;
    }

    /** Whether this item has nested blocks (beyond its text). */
    public boolean hasText() {
        return text != null && !text.isEmpty();
    }
}
