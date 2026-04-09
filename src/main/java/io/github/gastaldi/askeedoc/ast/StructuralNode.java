package io.github.gastaldi.askeedoc.ast;

import java.util.*;
import java.util.stream.Stream;

/**
 * Base class for block-level nodes that can contain other blocks or text content.
 */
public abstract class StructuralNode extends Node {

    private String title;
    private String style;
    private ContentModel contentModel;
    private final List<StructuralNode> blocks = new ArrayList<>();
    private final List<String> sourceLines = new ArrayList<>();
    private int level;

    protected StructuralNode(Context context, ContentModel contentModel) {
        super(context);
        this.contentModel = contentModel;
    }

    /** The title of this block, if any. */
    public String title() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    /** The block style (e.g., "source", "NOTE", "verse"). */
    public String style() {
        return style;
    }

    public void setStyle(String style) {
        this.style = style;
    }

    /** The content model of this block. */
    public ContentModel contentModel() {
        return contentModel;
    }

    public void setContentModel(ContentModel contentModel) {
        this.contentModel = contentModel;
    }

    /** The nesting level (0 for document, 1+ for sections/lists). */
    public int level() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    /** Direct child blocks. */
    public List<StructuralNode> blocks() {
        return Collections.unmodifiableList(blocks);
    }

    /** Add a child block. */
    public void addBlock(StructuralNode block) {
        block.setParent(this);
        blocks.add(block);
    }

    /** The raw source lines of this block (for simple/verbatim content). */
    public List<String> sourceLines() {
        return sourceLines;
    }

    /** Set the source lines. */
    public void setSourceLines(List<String> lines) {
        this.sourceLines.clear();
        this.sourceLines.addAll(lines);
    }

    /** Get the source text as a single string. */
    public String source() {
        return String.join("\n", sourceLines);
    }

    /** Check if this block has child blocks. */
    public boolean hasBlocks() {
        return !blocks.isEmpty();
    }

    /**
     * Find all descendant nodes of a given type.
     */
    @SuppressWarnings("unchecked")
    public <T extends StructuralNode> List<T> findAll(Class<T> type) {
        List<T> result = new ArrayList<>();
        for (StructuralNode block : blocks) {
            if (type.isInstance(block)) {
                result.add((T) block);
            }
            result.addAll(block.findAll(type));
        }
        return result;
    }

    /**
     * Find the first descendant node of a given type.
     */
    @SuppressWarnings("unchecked")
    public <T extends StructuralNode> Optional<T> findFirst(Class<T> type) {
        for (StructuralNode block : blocks) {
            if (type.isInstance(block)) {
                return Optional.of((T) block);
            }
            Optional<T> found = block.findFirst(type);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    /**
     * Stream all descendant blocks depth-first.
     */
    public Stream<StructuralNode> stream() {
        return blocks.stream().flatMap(b -> Stream.concat(Stream.of(b), b.stream()));
    }

    /** Get all direct child sections. */
    public List<Section> sections() {
        return blocks.stream()
                .filter(b -> b instanceof Section)
                .map(b -> (Section) b)
                .toList();
    }
}
