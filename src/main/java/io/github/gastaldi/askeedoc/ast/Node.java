package io.github.gastaldi.askeedoc.ast;

import java.util.*;

/**
 * Base class for all nodes in the AsciiDoc document model.
 */
public abstract class Node {

    private final Context context;
    private Node parent;
    private String id;
    private final List<String> roles = new ArrayList<>();
    private final Map<String, String> attributes = new LinkedHashMap<>();

    protected Node(Context context) {
        this.context = context;
    }

    /** The context (type) of this node. */
    public Context context() {
        return context;
    }

    /** The parent node, or {@code null} for the document root. */
    public Node parent() {
        return parent;
    }

    public void setParent(Node parent) {
        this.parent = parent;
    }

    /** The unique ID of this node, if assigned. */
    public String id() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    /** Roles (CSS classes) assigned to this node. */
    public List<String> roles() {
        return roles;
    }

    /** Element attributes on this node. */
    public Map<String, String> attributes() {
        return attributes;
    }

    /** Get an attribute value, or {@code null} if not set. */
    public String attr(String name) {
        return attributes.get(name);
    }

    /** Get an attribute value with a default. */
    public String attr(String name, String defaultValue) {
        return attributes.getOrDefault(name, defaultValue);
    }

    /** Returns the owning Document by walking up the parent chain. */
    public Document document() {
        Node n = this;
        while (n != null) {
            if (n instanceof Document doc) return doc;
            n = n.parent();
        }
        return null;
    }
}
