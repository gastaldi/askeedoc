package io.github.gastaldi.askeedoc.converter;

import io.github.gastaldi.askeedoc.ast.*;
import io.github.gastaldi.askeedoc.parser.InlineParser;

import java.util.*;

/**
 * Converts a parsed AsciiDoc document to HTML5.
 */
public class HtmlConverter implements Converter<String> {

    private boolean standalone = true;
    private Document document;

    public HtmlConverter() {}

    /** Set whether to produce a standalone HTML document (with html/head/body). Default: true. */
    public HtmlConverter standalone(boolean standalone) {
        this.standalone = standalone;
        return this;
    }

    @Override
    public String convert(Document document) {
        this.document = document;
        StringBuilder sb = new StringBuilder();

        if (standalone) {
            sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n");
            sb.append("<meta charset=\"UTF-8\">\n");
            sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
            if (document.doctitle() != null) {
                sb.append("<title>").append(escape(document.doctitle())).append("</title>\n");
            }
            if (document.author() != null) {
                sb.append("<meta name=\"author\" content=\"").append(escape(document.author().fullName())).append("\">\n");
            }
            sb.append("<style>\n").append(defaultStylesheet()).append("\n</style>\n");
            sb.append("</head>\n<body>\n");
            sb.append("<div id=\"content\">\n");
        }

        // Document header
        if (document.doctitle() != null) {
            sb.append("<h1>").append(inline(document.doctitle())).append("</h1>\n");
            if (document.author() != null) {
                sb.append("<div class=\"details\">\n");
                sb.append("<span class=\"author\">").append(escape(document.author().fullName())).append("</span>\n");
                if (document.author().email() != null) {
                    sb.append("<span class=\"email\"><a href=\"mailto:")
                            .append(escape(document.author().email())).append("\">")
                            .append(escape(document.author().email())).append("</a></span>\n");
                }
                sb.append("</div>\n");
            }
        }

        // Document body
        for (StructuralNode block : document.blocks()) {
            convertBlock(sb, block);
        }

        if (standalone) {
            sb.append("</div>\n</body>\n</html>\n");
        }

        return sb.toString();
    }

    /**
     * Convert a document to an HTML body fragment (no html/head/body wrapper).
     */
    public String convertBody(Document document) {
        return new HtmlConverter().standalone(false).convert(document);
    }

    private void convertBlock(StringBuilder sb, StructuralNode block) {
        switch (block.context()) {
            case SECTION -> convertSection(sb, (Section) block);
            case PARAGRAPH -> convertParagraph(sb, (Block) block);
            case LISTING -> convertListing(sb, (Block) block);
            case LITERAL -> convertLiteral(sb, (Block) block);
            case SIDEBAR -> convertSidebar(sb, (Block) block);
            case EXAMPLE -> convertExample(sb, (Block) block);
            case QUOTE -> convertQuote(sb, (Block) block);
            case VERSE -> convertVerse(sb, (Block) block);
            case ADMONITION -> convertAdmonition(sb, (Block) block);
            case OPEN -> convertOpen(sb, (Block) block);
            case PASS -> convertPass(sb, (Block) block);
            case ULIST -> convertUnorderedList(sb, (ListBlock) block);
            case OLIST -> convertOrderedList(sb, (ListBlock) block);
            case DLIST -> convertDescriptionList(sb, (ListBlock) block);
            case TABLE -> convertTable(sb, (Table) block);
            case IMAGE -> convertImage(sb, (Block) block);
            case VIDEO -> convertVideo(sb, (Block) block);
            case AUDIO -> convertAudio(sb, (Block) block);
            case THEMATIC_BREAK -> sb.append("<hr>\n");
            case PAGE_BREAK -> sb.append("<div style=\"page-break-after: always;\"></div>\n");
            case FLOATING_TITLE -> convertFloatingTitle(sb, (Block) block);
            case TOC -> convertToc(sb);
            case PREAMBLE -> convertPreamble(sb, block);
            default -> {
                // Fallback: render as paragraph
                if (!block.sourceLines().isEmpty()) {
                    sb.append("<p>").append(inline(block.source())).append("</p>\n");
                }
                for (StructuralNode child : block.blocks()) {
                    convertBlock(sb, child);
                }
            }
        }
    }

    private void convertSection(StringBuilder sb, Section section) {
        int level = section.level();
        String tag = "h" + Math.min(level + 1, 6);
        String id = section.id() != null ? section.id() : "";

        sb.append("<div class=\"sect").append(level).append("\"");
        if (!id.isEmpty()) sb.append(" id=\"").append(escape(id)).append("\"");
        sb.append(">\n");
        sb.append("<").append(tag);
        if (!id.isEmpty()) sb.append(" id=\"").append(escape(id)).append("_title\"");
        sb.append(">").append(inline(section.title())).append("</").append(tag).append(">\n");

        sb.append("<div class=\"sectionbody\">\n");
        for (StructuralNode block : section.blocks()) {
            convertBlock(sb, block);
        }
        sb.append("</div>\n</div>\n");
    }

    private void convertParagraph(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "paragraph");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<p>").append(inline(block.source())).append("</p>\n");
        closeBlockDiv(sb);
    }

    private void convertListing(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "listingblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<div class=\"content\">\n<pre class=\"highlight\">");
        String lang = block.attr("language");
        if (lang != null || "source".equals(block.style())) {
            sb.append("<code");
            if (lang != null) {
                sb.append(" class=\"language-").append(escape(lang)).append("\" data-lang=\"").append(escape(lang)).append("\"");
            }
            sb.append(">");
            sb.append(escape(block.source()));
            sb.append("</code>");
        } else {
            sb.append(escape(block.source()));
        }
        sb.append("</pre>\n</div>\n");
        closeBlockDiv(sb);
    }

    private void convertLiteral(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "literalblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<div class=\"content\">\n<pre>").append(escape(block.source())).append("</pre>\n</div>\n");
        closeBlockDiv(sb);
    }

    private void convertSidebar(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "sidebarblock");
        sb.append("<div class=\"content\">\n");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        for (StructuralNode child : block.blocks()) {
            convertBlock(sb, child);
        }
        sb.append("</div>\n");
        closeBlockDiv(sb);
    }

    private void convertExample(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "exampleblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<div class=\"content\">\n");
        for (StructuralNode child : block.blocks()) {
            convertBlock(sb, child);
        }
        sb.append("</div>\n");
        closeBlockDiv(sb);
    }

    private void convertQuote(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "quoteblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<blockquote>\n");
        if (block.contentModel() == ContentModel.COMPOUND) {
            for (StructuralNode child : block.blocks()) {
                convertBlock(sb, child);
            }
        } else {
            sb.append("<p>").append(inline(block.source())).append("</p>\n");
        }
        sb.append("</blockquote>\n");
        String attribution = block.attr("attribution");
        if (attribution != null) {
            sb.append("<div class=\"attribution\">\n&#8212; ").append(escape(attribution));
            String citetitle = block.attr("citetitle");
            if (citetitle != null) {
                sb.append("<br>\n<cite>").append(escape(citetitle)).append("</cite>");
            }
            sb.append("\n</div>\n");
        }
        closeBlockDiv(sb);
    }

    private void convertVerse(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "verseblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<pre class=\"content\">").append(inline(block.source())).append("</pre>\n");
        String attribution = block.attr("attribution");
        if (attribution != null) {
            sb.append("<div class=\"attribution\">\n&#8212; ").append(escape(attribution));
            String citetitle = block.attr("citetitle");
            if (citetitle != null) {
                sb.append("<br>\n<cite>").append(escape(citetitle)).append("</cite>");
            }
            sb.append("\n</div>\n");
        }
        closeBlockDiv(sb);
    }

    private void convertAdmonition(StringBuilder sb, Block block) {
        String label = block.style() != null ? block.style() : "NOTE";
        String name = label.toLowerCase();
        openBlockDiv(sb, block, "admonitionblock " + name);
        sb.append("<table>\n<tr>\n<td class=\"icon\">\n");
        sb.append("<div class=\"title\">").append(escape(label)).append("</div>\n");
        sb.append("</td>\n<td class=\"content\">\n");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        if (block.contentModel() == ContentModel.COMPOUND) {
            for (StructuralNode child : block.blocks()) {
                convertBlock(sb, child);
            }
        } else {
            sb.append(inline(block.source()));
        }
        sb.append("\n</td>\n</tr>\n</table>\n");
        closeBlockDiv(sb);
    }

    private void convertOpen(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "openblock");
        sb.append("<div class=\"content\">\n");
        for (StructuralNode child : block.blocks()) {
            convertBlock(sb, child);
        }
        sb.append("</div>\n");
        closeBlockDiv(sb);
    }

    private void convertPass(StringBuilder sb, Block block) {
        sb.append(block.source()).append("\n");
    }

    private void convertUnorderedList(StringBuilder sb, ListBlock list) {
        openBlockDiv(sb, list, "ulist");
        if (list.title() != null) {
            sb.append("<div class=\"title\">").append(inline(list.title())).append("</div>\n");
        }
        sb.append("<ul>\n");
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                sb.append("<li>\n<p>").append(inline(li.text())).append("</p>\n");
                for (StructuralNode child : li.blocks()) {
                    convertBlock(sb, child);
                }
                sb.append("</li>\n");
            }
        }
        sb.append("</ul>\n");
        closeBlockDiv(sb);
    }

    private void convertOrderedList(StringBuilder sb, ListBlock list) {
        openBlockDiv(sb, list, "olist");
        if (list.title() != null) {
            sb.append("<div class=\"title\">").append(inline(list.title())).append("</div>\n");
        }
        String listStyle = list.style();
        sb.append("<ol");
        if (listStyle != null) {
            sb.append(" class=\"").append(escape(listStyle)).append("\"");
            String type = switch (listStyle.toLowerCase()) {
                case "loweralpha" -> "a";
                case "upperalpha" -> "A";
                case "lowerroman" -> "i";
                case "upperroman" -> "I";
                default -> null;
            };
            if (type != null) sb.append(" type=\"").append(type).append("\"");
        }
        sb.append(">\n");
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                sb.append("<li>\n<p>").append(inline(li.text())).append("</p>\n");
                for (StructuralNode child : li.blocks()) {
                    convertBlock(sb, child);
                }
                sb.append("</li>\n");
            }
        }
        sb.append("</ol>\n");
        closeBlockDiv(sb);
    }

    private void convertDescriptionList(StringBuilder sb, ListBlock list) {
        openBlockDiv(sb, list, "dlist");
        if (list.title() != null) {
            sb.append("<div class=\"title\">").append(inline(list.title())).append("</div>\n");
        }
        sb.append("<dl>\n");
        for (StructuralNode item : list.blocks()) {
            if (item instanceof ListItem li) {
                for (String term : li.terms()) {
                    sb.append("<dt>").append(inline(term)).append("</dt>\n");
                }
                if (li.hasText()) {
                    sb.append("<dd>\n<p>").append(inline(li.text())).append("</p>\n");
                    for (StructuralNode child : li.blocks()) {
                        convertBlock(sb, child);
                    }
                    sb.append("</dd>\n");
                }
            }
        }
        sb.append("</dl>\n");
        closeBlockDiv(sb);
    }

    private void convertTable(StringBuilder sb, Table table) {
        openBlockDiv(sb, table, "tableblock");
        if (table.title() != null) {
            sb.append("<div class=\"title\">").append(inline(table.title())).append("</div>\n");
        }
        sb.append("<table class=\"tableblock frame-all grid-all stretch\">\n");

        // Colgroup
        if (!table.columns().isEmpty()) {
            sb.append("<colgroup>\n");
            for (Table.Column col : table.columns()) {
                sb.append("<col");
                sb.append(">\n");
            }
            sb.append("</colgroup>\n");
        }

        // Header
        if (table.hasHeader()) {
            sb.append("<thead>\n");
            for (Table.Row row : table.header()) {
                sb.append("<tr>\n");
                for (Table.Cell cell : row.cells()) {
                    sb.append("<th class=\"tableblock halign-left valign-top\">")
                            .append(inline(cell.text() != null ? cell.text() : ""))
                            .append("</th>\n");
                }
                sb.append("</tr>\n");
            }
            sb.append("</thead>\n");
        }

        // Body
        if (!table.body().isEmpty()) {
            sb.append("<tbody>\n");
            for (Table.Row row : table.body()) {
                sb.append("<tr>\n");
                for (Table.Cell cell : row.cells()) {
                    sb.append("<td class=\"tableblock halign-left valign-top\"><p class=\"tableblock\">")
                            .append(inline(cell.text() != null ? cell.text() : ""))
                            .append("</p></td>\n");
                }
                sb.append("</tr>\n");
            }
            sb.append("</tbody>\n");
        }

        // Footer
        if (table.hasFooter()) {
            sb.append("<tfoot>\n");
            for (Table.Row row : table.footer()) {
                sb.append("<tr>\n");
                for (Table.Cell cell : row.cells()) {
                    sb.append("<td class=\"tableblock halign-left valign-top\"><p class=\"tableblock\">")
                            .append(inline(cell.text() != null ? cell.text() : ""))
                            .append("</p></td>\n");
                }
                sb.append("</tr>\n");
            }
            sb.append("</tfoot>\n");
        }

        sb.append("</table>\n");
        closeBlockDiv(sb);
    }

    private void convertImage(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "imageblock");
        if (block.title() != null) {
            sb.append("<div class=\"title\">").append(inline(block.title())).append("</div>\n");
        }
        sb.append("<div class=\"content\">\n");
        String target = block.attr("target");
        String alt = block.attr("alt", target != null ? target : "");
        sb.append("<img src=\"").append(escape(target != null ? target : "")).append("\" alt=\"").append(escape(alt)).append("\"");
        if (block.attr("width") != null) sb.append(" width=\"").append(escape(block.attr("width"))).append("\"");
        if (block.attr("height") != null) sb.append(" height=\"").append(escape(block.attr("height"))).append("\"");
        sb.append(">\n</div>\n");
        closeBlockDiv(sb);
    }

    private void convertVideo(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "videoblock");
        String target = block.attr("target");
        sb.append("<div class=\"content\">\n");
        sb.append("<video src=\"").append(escape(target != null ? target : "")).append("\" controls>Your browser does not support the video tag.</video>\n");
        sb.append("</div>\n");
        closeBlockDiv(sb);
    }

    private void convertAudio(StringBuilder sb, Block block) {
        openBlockDiv(sb, block, "audioblock");
        String target = block.attr("target");
        sb.append("<div class=\"content\">\n");
        sb.append("<audio src=\"").append(escape(target != null ? target : "")).append("\" controls>Your browser does not support the audio tag.</audio>\n");
        sb.append("</div>\n");
        closeBlockDiv(sb);
    }

    private void convertFloatingTitle(StringBuilder sb, Block block) {
        int level = block.level();
        String tag = "h" + Math.min(level + 1, 6);
        sb.append("<").append(tag).append(" class=\"discrete\"");
        if (block.id() != null) sb.append(" id=\"").append(escape(block.id())).append("\"");
        sb.append(">").append(inline(block.title())).append("</").append(tag).append(">\n");
    }

    private void convertToc(StringBuilder sb) {
        if (document == null) return;
        sb.append("<div id=\"toc\" class=\"toc\">\n");
        sb.append("<div id=\"toctitle\">Table of Contents</div>\n");
        List<Section> sections = document.findAll(Section.class);
        if (!sections.isEmpty()) {
            sb.append("<ul>\n");
            for (Section section : sections) {
                if (section.level() == 1) {
                    sb.append("<li><a href=\"#").append(escape(section.id() != null ? section.id() : "")).append("\">")
                            .append(inline(section.title())).append("</a></li>\n");
                }
            }
            sb.append("</ul>\n");
        }
        sb.append("</div>\n");
    }

    private void convertPreamble(StringBuilder sb, StructuralNode block) {
        sb.append("<div id=\"preamble\">\n<div class=\"sectionbody\">\n");
        for (StructuralNode child : block.blocks()) {
            convertBlock(sb, child);
        }
        sb.append("</div>\n</div>\n");
    }

    // --- Helpers ---

    private void openBlockDiv(StringBuilder sb, StructuralNode block, String cssClass) {
        sb.append("<div class=\"").append(cssClass);
        if (!block.roles().isEmpty()) {
            sb.append(" ").append(String.join(" ", block.roles()));
        }
        sb.append("\"");
        if (block.id() != null) {
            sb.append(" id=\"").append(escape(block.id())).append("\"");
        }
        sb.append(">\n");
    }

    private void closeBlockDiv(StringBuilder sb) {
        sb.append("</div>\n");
    }

    private String inline(String text) {
        if (text == null) return "";
        Map<String, String> attrs = document != null ? document.headerAttributes() : Map.of();
        return InlineParser.parse(text, attrs);
    }

    private String escape(String text) {
        return InlineParser.escapeHtml(text);
    }

    private String defaultStylesheet() {
        return """
                body {
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
                  line-height: 1.6;
                  color: #333;
                  max-width: 50em;
                  margin: 0 auto;
                  padding: 2em;
                }
                h1, h2, h3, h4, h5, h6 { color: #2c3e50; margin-top: 1.5em; }
                h1 { border-bottom: 2px solid #eee; padding-bottom: 0.3em; }
                pre { background: #f6f8fa; border: 1px solid #e1e4e8; border-radius: 4px; padding: 1em; overflow-x: auto; }
                code { background: #f0f0f0; padding: 0.2em 0.4em; border-radius: 3px; font-size: 0.9em; }
                pre code { background: none; padding: 0; }
                blockquote { border-left: 4px solid #ddd; margin: 0; padding: 0.5em 1em; color: #666; }
                table { border-collapse: collapse; width: 100%; margin: 1em 0; }
                th, td { border: 1px solid #ddd; padding: 0.5em; text-align: left; }
                th { background: #f6f8fa; }
                .admonitionblock table { border: none; }
                .admonitionblock td.icon { padding-right: 1em; font-weight: bold; text-transform: uppercase; }
                .admonitionblock.note td.icon .title { color: #1976d2; }
                .admonitionblock.tip td.icon .title { color: #388e3c; }
                .admonitionblock.warning td.icon .title { color: #f57c00; }
                .admonitionblock.caution td.icon .title { color: #d32f2f; }
                .admonitionblock.important td.icon .title { color: #7b1fa2; }
                .sidebarblock { background: #f8f8f8; border: 1px solid #e0e0e0; border-radius: 4px; padding: 1em; margin: 1em 0; }
                .sidebarblock > .content > .title { font-weight: bold; text-align: center; }
                .exampleblock { border: 1px solid #e0e0e0; border-radius: 4px; padding: 1em; margin: 1em 0; }
                .exampleblock > .title { font-weight: bold; font-style: italic; }
                .imageblock { text-align: center; }
                .imageblock img { max-width: 100%; }
                .title { font-weight: bold; }
                .details { color: #666; margin-bottom: 1.5em; }
                .verseblock pre { font-family: inherit; background: none; border: none; }
                mark { background: #ff0; padding: 0.1em; }
                .keyseq kbd { background: #f0f0f0; border: 1px solid #ccc; border-radius: 3px; padding: 0.1em 0.3em; font-size: 0.85em; }
                """;
    }
}
