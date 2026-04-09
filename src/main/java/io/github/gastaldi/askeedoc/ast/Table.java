package io.github.gastaldi.askeedoc.ast;

import java.util.*;

/**
 * A table in the document.
 */
public class Table extends StructuralNode {

    private final List<Column> columns = new ArrayList<>();
    private final List<Row> header = new ArrayList<>();
    private final List<Row> body = new ArrayList<>();
    private final List<Row> footer = new ArrayList<>();

    public Table() {
        super(Context.TABLE, ContentModel.TABLE);
    }

    public List<Column> columns() {
        return columns;
    }

    public List<Row> header() {
        return header;
    }

    public List<Row> body() {
        return body;
    }

    public List<Row> footer() {
        return footer;
    }

    public boolean hasHeader() {
        return !header.isEmpty();
    }

    public boolean hasFooter() {
        return !footer.isEmpty();
    }

    /**
     * A table column definition.
     */
    public static class Column {
        private int index;
        private String halign = "left";
        private String valign = "top";
        private String style;
        private int width = 1;

        public Column(int index) {
            this.index = index;
        }

        public int index() { return index; }
        public String halign() { return halign; }
        public void setHalign(String halign) { this.halign = halign; }
        public String valign() { return valign; }
        public void setValign(String valign) { this.valign = valign; }
        public String style() { return style; }
        public void setStyle(String style) { this.style = style; }
        public int width() { return width; }
        public void setWidth(int width) { this.width = width; }
    }

    /**
     * A table row.
     */
    public static class Row {
        private final List<Cell> cells = new ArrayList<>();

        public List<Cell> cells() {
            return cells;
        }

        public void addCell(Cell cell) {
            cells.add(cell);
        }
    }

    /**
     * A table cell.
     */
    public static class Cell {
        private String text;
        private String style;
        private int colspan = 1;
        private int rowspan = 1;
        private String halign;
        private String valign;
        private final List<StructuralNode> innerBlocks = new ArrayList<>();

        public Cell() {}

        public Cell(String text) {
            this.text = text;
        }

        public String text() { return text; }
        public void setText(String text) { this.text = text; }
        public String style() { return style; }
        public void setStyle(String style) { this.style = style; }
        public int colspan() { return colspan; }
        public void setColspan(int colspan) { this.colspan = colspan; }
        public int rowspan() { return rowspan; }
        public void setRowspan(int rowspan) { this.rowspan = rowspan; }
        public String halign() { return halign; }
        public void setHalign(String halign) { this.halign = halign; }
        public String valign() { return valign; }
        public void setValign(String valign) { this.valign = valign; }
        public List<StructuralNode> innerBlocks() { return innerBlocks; }
    }
}
