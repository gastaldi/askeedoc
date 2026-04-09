package io.github.gastaldi.askeedoc.parser;

import java.util.Map;
import java.util.regex.*;

/**
 * Parses inline AsciiDoc markup and converts it to the target format.
 * Handles bold, italic, monospace, links, images, attribute references, etc.
 */
public class InlineParser {

    // Constrained (single-char) formatting: must be bounded by non-word chars or start/end
    private static final Pattern STRONG = Pattern.compile("(?<=^|\\W)\\*(?!\\s)(.+?)(?<!\\s)\\*(?=$|\\W)");
    private static final Pattern EMPHASIS = Pattern.compile("(?<=^|\\W)_(?!\\s)(.+?)(?<!\\s)_(?=$|\\W)");
    private static final Pattern MONOSPACE = Pattern.compile("(?<=^|\\W)`(?!\\s)(.+?)(?<!\\s)`(?=$|\\W)");
    private static final Pattern DOUBLE_STRONG = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern DOUBLE_EMPHASIS = Pattern.compile("__(.+?)__");
    private static final Pattern DOUBLE_MONOSPACE = Pattern.compile("``(.+?)``");
    private static final Pattern MARK = Pattern.compile("#(.+?)#");
    private static final Pattern SUPERSCRIPT = Pattern.compile("\\^(.+?)\\^");
    private static final Pattern SUBSCRIPT = Pattern.compile("~(.+?)~");

    // Links and macros
    private static final Pattern LINK_MACRO = Pattern.compile("link:([^\\[]+)\\[([^\\]]*)\\]");
    private static final Pattern URL_AUTOLINK = Pattern.compile("(https?://[^\\s\\[]+)\\[([^\\]]*)\\]");
    private static final Pattern BARE_URL = Pattern.compile("(?<![\"=:/])\\b(https?://[^\\s\\[<]+)");
    private static final Pattern INLINE_IMAGE = Pattern.compile("image:([^:\\[]+)\\[([^\\]]*)\\]");
    private static final Pattern XREF = Pattern.compile("<<([^,>]+)(?:,([^>]+))?>>"); // <<id,text>>
    private static final Pattern FOOTNOTE = Pattern.compile("footnote:\\[([^\\]]*)\\]");
    private static final Pattern INLINE_PASS = Pattern.compile("pass:\\[([^\\]]*)\\]");
    private static final Pattern INLINE_PASS_SUBS = Pattern.compile("pass:([a-z,]+)\\[([^\\]]*)\\]");
    private static final Pattern KBD_MACRO = Pattern.compile("kbd:\\[([^\\]]*)\\]");
    private static final Pattern BTN_MACRO = Pattern.compile("btn:\\[([^\\]]*)\\]");
    private static final Pattern MENU_MACRO = Pattern.compile("menu:([^\\[]+)\\[([^\\]]*)\\]");

    // Attribute reference
    private static final Pattern ATTR_REF = Pattern.compile("\\{([a-zA-Z0-9_][a-zA-Z0-9_-]*)\\}");

    // Character replacements
    private static final String[][] REPLACEMENTS = {
            {"(C)", "&copy;"},
            {"(R)", "&reg;"},
            {"(TM)", "&trade;"},
            {"--", "&mdash;"},
            {"...", "&hellip;"},
            {"->", "&rarr;"},
            {"<-", "&larr;"},
            {"=>", "&rArr;"},
            {"<=", "&lArr;"},
    };

    // Line break
    private static final Pattern HARD_LINE_BREAK = Pattern.compile(" \\+$", Pattern.MULTILINE);

    private InlineParser() {}

    /**
     * Parse inline markup and produce HTML output.
     */
    public static String parse(String text, Map<String, String> documentAttributes) {
        if (text == null || text.isEmpty()) return "";

        // 1. Escape HTML special chars (but preserve pass-through content)
        text = processPassthroughs(text);

        // 2. Attribute references
        text = resolveAttributes(text, documentAttributes);

        // 3. Inline macros (before formatting to avoid conflicts)
        text = processInlineMacros(text);

        // 4. Text formatting
        text = processFormatting(text);

        // 5. Character replacements
        text = processReplacements(text);

        // 6. Hard line breaks
        text = HARD_LINE_BREAK.matcher(text).replaceAll("<br>");

        return text;
    }

    /**
     * Escape HTML special characters.
     */
    public static String escapeHtml(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String processPassthroughs(String text) {
        // Process pass:[] macros first - content inside should not be processed
        // For now, handle pass:[] by preserving content as-is
        text = INLINE_PASS.matcher(text).replaceAll("$1");
        text = INLINE_PASS_SUBS.matcher(text).replaceAll("$2");

        // Process backtick-quoted passthrough (single plus)
        text = text.replaceAll("\\+(.+?)\\+", "$1");

        return text;
    }

    private static String resolveAttributes(String text, Map<String, String> attrs) {
        if (attrs == null || attrs.isEmpty()) return text;
        Matcher m = ATTR_REF.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1).toLowerCase();
            String value = attrs.get(name);
            m.appendReplacement(sb, value != null ? Matcher.quoteReplacement(value) : Matcher.quoteReplacement(m.group(0)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String processInlineMacros(String text) {
        // Cross references: <<id,text>>
        text = XREF.matcher(text).replaceAll(m -> {
            String id = m.group(1);
            String label = m.group(2) != null ? m.group(2) : id;
            return "<a href=\"#" + id + "\">" + label + "</a>";
        });

        // Link macros: link:url[text]
        text = LINK_MACRO.matcher(text).replaceAll(m -> {
            String url = m.group(1);
            String label = m.group(2).isEmpty() ? url : m.group(2);
            return "<a href=\"" + url + "\">" + label + "</a>";
        });

        // URL with brackets: https://example.com[text]
        text = URL_AUTOLINK.matcher(text).replaceAll(m -> {
            String url = m.group(1);
            String label = m.group(2).isEmpty() ? url : m.group(2);
            return "<a href=\"" + url + "\">" + label + "</a>";
        });

        // Bare URLs
        text = BARE_URL.matcher(text).replaceAll(m -> {
            String url = m.group(1);
            return "<a href=\"" + url + "\">" + url + "</a>";
        });

        // Inline images: image:file.png[alt]
        text = INLINE_IMAGE.matcher(text).replaceAll(m -> {
            String src = m.group(1);
            String alt = m.group(2);
            return "<img src=\"" + src + "\" alt=\"" + alt + "\">";
        });

        // Keyboard macro: kbd:[Ctrl+C]
        text = KBD_MACRO.matcher(text).replaceAll(m -> {
            String[] keys = m.group(1).split("\\+");
            StringBuilder sb = new StringBuilder("<span class=\"keyseq\">");
            for (int i = 0; i < keys.length; i++) {
                if (i > 0) sb.append("+");
                sb.append("<kbd>").append(keys[i].trim()).append("</kbd>");
            }
            sb.append("</span>");
            return sb.toString();
        });

        // Button macro: btn:[OK]
        text = BTN_MACRO.matcher(text).replaceAll("<b class=\"button\">$1</b>");

        // Menu macro: menu:File[Save]
        text = MENU_MACRO.matcher(text).replaceAll(m -> {
            String menu = m.group(1);
            String[] items = m.group(2).split("\\s*>\\s*");
            StringBuilder sb = new StringBuilder("<span class=\"menuseq\"><span class=\"menu\">" + menu + "</span>");
            for (String item : items) {
                if (!item.isEmpty()) {
                    sb.append("&#160;&#9656; <span class=\"menuitem\">").append(item.trim()).append("</span>");
                }
            }
            sb.append("</span>");
            return sb.toString();
        });

        // Footnotes: footnote:[text]
        text = FOOTNOTE.matcher(text).replaceAll("<sup class=\"footnote\">[$1]</sup>");

        return text;
    }

    private static String processFormatting(String text) {
        // Unconstrained (double-char) formatting first
        text = DOUBLE_STRONG.matcher(text).replaceAll("<strong>$1</strong>");
        text = DOUBLE_EMPHASIS.matcher(text).replaceAll("<em>$1</em>");
        text = DOUBLE_MONOSPACE.matcher(text).replaceAll("<code>$1</code>");

        // Constrained (single-char) formatting
        text = STRONG.matcher(text).replaceAll("<strong>$1</strong>");
        text = EMPHASIS.matcher(text).replaceAll("<em>$1</em>");
        text = MONOSPACE.matcher(text).replaceAll("<code>$1</code>");

        // Other formatting
        text = MARK.matcher(text).replaceAll("<mark>$1</mark>");
        text = SUPERSCRIPT.matcher(text).replaceAll("<sup>$1</sup>");
        text = SUBSCRIPT.matcher(text).replaceAll("<sub>$1</sub>");

        return text;
    }

    private static String processReplacements(String text) {
        for (String[] replacement : REPLACEMENTS) {
            text = text.replace(replacement[0], replacement[1]);
        }
        return text;
    }
}
