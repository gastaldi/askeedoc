package io.github.gastaldi.askeedoc.ast;

/**
 * A list block (ordered or unordered).
 */
public class ListBlock extends StructuralNode {

    public ListBlock(Context context) {
        super(context, ContentModel.COMPOUND);
        if (context != Context.ULIST && context != Context.OLIST && context != Context.DLIST && context != Context.COLIST) {
            throw new IllegalArgumentException("Invalid list context: " + context);
        }
    }

    /** Create an unordered list. */
    public static ListBlock unordered() {
        return new ListBlock(Context.ULIST);
    }

    /** Create an ordered list. */
    public static ListBlock ordered() {
        return new ListBlock(Context.OLIST);
    }

    /** Create a description list. */
    public static ListBlock description() {
        return new ListBlock(Context.DLIST);
    }

    /** Whether this is an ordered list. */
    public boolean isOrdered() {
        return context() == Context.OLIST;
    }

    /** Whether this is an unordered list. */
    public boolean isUnordered() {
        return context() == Context.ULIST;
    }

    /** Whether this is a description list. */
    public boolean isDescription() {
        return context() == Context.DLIST;
    }
}
