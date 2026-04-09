package io.github.gastaldi.askeedoc.parser;

import io.github.gastaldi.askeedoc.ast.*;

import java.util.*;
import java.util.regex.*;

/**
 * Parses AsciiDoc source text into a {@link Document} AST.
 */
public class Parser {

    // Section title: = Title, == Title, etc.
    private static final Pattern SECTION_TITLE = Pattern.compile("^(={1,6})\\s+(.+)$");

    // Attribute entry: :name: value
    private static final Pattern ATTRIBUTE_ENTRY = Pattern.compile("^:([a-zA-Z0-9_][a-zA-Z0-9_-]*)(!)?:\\s*(.*)$");
    // Unset attribute: :!name:
    private static final Pattern ATTRIBUTE_UNSET = Pattern.compile("^:!([a-zA-Z0-9_][a-zA-Z0-9_-]*):\\s*$");

    // Block anchor: [#id]  or  [[id]]
    private static final Pattern BLOCK_ANCHOR = Pattern.compile("^\\[\\[([^\\]]+)\\]\\]$");

    // Block attribute list: [source,ruby] or [#id.role] etc.
    private static final Pattern BLOCK_ATTR_LIST = Pattern.compile("^\\[([^\\]]*)\\]$");

    // Block title: .Title text
    private static final Pattern BLOCK_TITLE = Pattern.compile("^\\.([^.\\s].*)$");

    // Delimiters
    private static final Pattern LISTING_DELIM = Pattern.compile("^-{4,}$");
    private static final Pattern FENCED_DELIM = Pattern.compile("^`{3,}$");
    private static final Pattern LITERAL_DELIM = Pattern.compile("^\\.{4,}$");
    private static final Pattern SIDEBAR_DELIM = Pattern.compile("^\\*{4,}$");
    private static final Pattern EXAMPLE_DELIM = Pattern.compile("^={4,}$");
    private static final Pattern QUOTE_DELIM = Pattern.compile("^_{4,}$");
    private static final Pattern PASS_DELIM = Pattern.compile("^\\+{4,}$");
    private static final Pattern OPEN_DELIM = Pattern.compile("^--$");
    private static final Pattern COMMENT_DELIM = Pattern.compile("^/{4,}$");
    private static final Pattern TABLE_DELIM = Pattern.compile("^\\|={3,}$");

    // List markers
    private static final Pattern ULIST_ITEM = Pattern.compile("^(\\*{1,5}|-)\\s+(.+)$");
    private static final Pattern OLIST_ITEM = Pattern.compile("^(\\.{1,5})\\s+(.+)$");
    private static final Pattern DLIST_ITEM = Pattern.compile("^(.+?)(:{2,4}|;;)\\s*(.*)$");
    private static final Pattern LIST_CONTINUATION = Pattern.compile("^\\+\\s*$");

    // Thematic break: ''' or ---
    private static final Pattern THEMATIC_BREAK = Pattern.compile("^'{3,}$");
    // Page break: <<<
    private static final Pattern PAGE_BREAK = Pattern.compile("^<{3,}$");

    // Block image macro: image::target[attrs]
    private static final Pattern BLOCK_IMAGE = Pattern.compile("^image::([^\\[]+)\\[([^\\]]*)\\]$");
    // Block video/audio macro
    private static final Pattern BLOCK_VIDEO = Pattern.compile("^video::([^\\[]+)\\[([^\\]]*)\\]$");
    private static final Pattern BLOCK_AUDIO = Pattern.compile("^audio::([^\\[]+)\\[([^\\]]*)\\]$");

    // TOC macro
    private static final Pattern TOC_MACRO = Pattern.compile("^toc::\\[([^\\]]*)\\]$");

    // Admonition labels
    private static final Set<String> ADMONITION_LABELS = Set.of("NOTE", "TIP", "WARNING", "CAUTION", "IMPORTANT");

    // Single-line comment
    private static final Pattern LINE_COMMENT = Pattern.compile("^//(?!/).*$");

    // Author line: First Last <email>
    private static final Pattern AUTHOR_LINE = Pattern.compile("^(.+?)(?:\\s+<([^>]+)>)?$");

    // Literal paragraph (indented)
    private static final Pattern INDENTED_LINE = Pattern.compile("^\\s+\\S.*$");

    // Admonition paragraph: NOTE: text
    private static final Pattern ADMONITION_PARA = Pattern.compile("^(NOTE|TIP|WARNING|CAUTION|IMPORTANT):\\s+(.+)$");

    private Parser() {}

    /**
     * Parse AsciiDoc source text into a Document.
     */
    public static Document parse(String source) {
        Reader reader = new Reader(source);
        Document document = new Document();
        parseDocument(reader, document);
        return document;
    }

    private static void parseDocument(Reader reader, Document document) {
        reader.skipBlankLines();

        // Parse header
        parseHeader(reader, document);

        // Parse body
        parseBlocks(reader, document, null);
    }

    private static void parseHeader(Reader reader, Document document) {
        if (!reader.hasMoreLines()) return;

        String line = reader.peekLine();
        if (line == null) return;

        // Check for document title (level-0 section title)
        Matcher titleMatch = SECTION_TITLE.matcher(line);
        if (titleMatch.matches() && titleMatch.group(1).length() == 1) {
            reader.readLine();
            document.setTitle(titleMatch.group(2).trim());
            document.headerAttributes().put("doctitle", document.title());

            // Author line must be immediately after the title (no blank line)
            if (reader.hasMoreLines()) {
                String authorLine = reader.peekLine();
                if (authorLine != null && !authorLine.isEmpty()
                        && !authorLine.startsWith(":")
                        && !authorLine.startsWith("=")
                        && !authorLine.startsWith("[")) {
                    Matcher authorMatch = AUTHOR_LINE.matcher(authorLine);
                    if (authorMatch.matches()) {
                        String name = authorMatch.group(1).trim();
                        String email = authorMatch.group(2);
                        // Only treat as author if it has an email or looks like a name (2+ words, capitalized)
                        if (email != null || (name.contains(" ") && Character.isUpperCase(name.charAt(0)))) {
                            document.setAuthor(new Document.Author(name, email));
                            document.headerAttributes().put("author", name);
                            if (email != null) {
                                document.headerAttributes().put("email", email);
                            }
                            reader.readLine();
                        }
                    }
                }
            }
        }

        // Parse header attributes
        while (reader.hasMoreLines()) {
            line = reader.peekLine();
            if (line == null || line.isEmpty()) {
                reader.skipBlankLines();
                // An empty line in the header signals end of header
                // (unless more attribute entries follow)
                if (reader.hasMoreLines()) {
                    String next = reader.peekLine();
                    if (next != null && next.startsWith(":")) {
                        continue;
                    }
                }
                break;
            }

            Matcher attrMatch = ATTRIBUTE_ENTRY.matcher(line);
            Matcher unsetMatch = ATTRIBUTE_UNSET.matcher(line);
            if (attrMatch.matches()) {
                reader.readLine();
                String name = attrMatch.group(1).toLowerCase();
                boolean unset = attrMatch.group(2) != null;
                if (unset) {
                    document.headerAttributes().remove(name);
                } else {
                    String value = attrMatch.group(3);
                    // Handle line continuation
                    value = readContinuedValue(reader, value);
                    document.headerAttributes().put(name, value);
                }
            } else if (unsetMatch.matches()) {
                reader.readLine();
                document.headerAttributes().remove(unsetMatch.group(1).toLowerCase());
            } else if (LINE_COMMENT.matcher(line).matches()) {
                reader.readLine(); // skip comment
            } else {
                break; // Not a header line
            }
        }
    }

    private static String readContinuedValue(Reader reader, String value) {
        while (value.endsWith(" \\") && reader.hasMoreLines()) {
            value = value.substring(0, value.length() - 2).stripTrailing();
            String nextLine = reader.readLine();
            if (nextLine != null) {
                value = value + " " + nextLine.stripLeading();
            }
        }
        return value;
    }

    /**
     * Parse blocks into a parent structural node.
     */
    private static void parseBlocks(Reader reader, StructuralNode parent, String endDelimiter) {
        BlockMetadata metadata = new BlockMetadata();

        while (reader.hasMoreLines()) {
            reader.skipBlankLines();
            if (!reader.hasMoreLines()) break;

            String line = reader.peekLine();
            if (line == null) break;

            // Check for end delimiter (for nested delimited blocks)
            if (endDelimiter != null && line.equals(endDelimiter)) {
                reader.readLine();
                break;
            }

            // Skip single-line comments
            if (LINE_COMMENT.matcher(line).matches()) {
                reader.readLine();
                continue;
            }

            // Block title: .Title
            Matcher titleMatch = BLOCK_TITLE.matcher(line);
            if (titleMatch.matches() && !OLIST_ITEM.matcher(line).matches()) {
                metadata.title = titleMatch.group(1);
                reader.readLine();
                continue;
            }

            // Block anchor: [[id]]
            Matcher anchorMatch = BLOCK_ANCHOR.matcher(line);
            if (anchorMatch.matches()) {
                metadata.id = anchorMatch.group(1);
                reader.readLine();
                continue;
            }

            // Block attribute list: [attrs]
            Matcher attrListMatch = BLOCK_ATTR_LIST.matcher(line);
            if (attrListMatch.matches() && !isTableDelimiter(line)) {
                parseBlockAttributeList(attrListMatch.group(1), metadata);
                reader.readLine();
                continue;
            }

            // Attribute entry in body
            Matcher attrMatch = ATTRIBUTE_ENTRY.matcher(line);
            if (attrMatch.matches()) {
                reader.readLine();
                String name = attrMatch.group(1).toLowerCase();
                boolean unset = attrMatch.group(2) != null;
                Document doc = (parent instanceof Document d) ? d : parent.document();
                if (doc != null) {
                    if (unset) {
                        doc.headerAttributes().remove(name);
                    } else {
                        String value = readContinuedValue(reader, attrMatch.group(3));
                        doc.headerAttributes().put(name, value);
                    }
                }
                continue;
            }

            Matcher unsetMatch = ATTRIBUTE_UNSET.matcher(line);
            if (unsetMatch.matches()) {
                reader.readLine();
                Document doc = (parent instanceof Document d) ? d : parent.document();
                if (doc != null) {
                    doc.headerAttributes().remove(unsetMatch.group(1).toLowerCase());
                }
                continue;
            }

            // Now try to parse an actual block
            StructuralNode block = parseBlock(reader, parent, metadata);
            if (block != null) {
                applyMetadata(block, metadata);
                parent.addBlock(block);
            }
            metadata = new BlockMetadata();
        }
    }

    private static StructuralNode parseBlock(Reader reader, StructuralNode parent, BlockMetadata metadata) {
        String line = reader.peekLine();
        if (line == null) return null;

        // Section title
        Matcher sectionMatch = SECTION_TITLE.matcher(line);
        if (sectionMatch.matches()) {
            int level = sectionMatch.group(1).length() - 1; // = is level 0, == is level 1, etc.
            if (level == 0) {
                // Level-0 in body is a floating title or ignored (doc title already parsed)
                reader.readLine();
                Block floating = new Block(Context.FLOATING_TITLE, ContentModel.EMPTY);
                floating.setTitle(sectionMatch.group(2).trim());
                floating.setLevel(level);
                return floating;
            }
            return parseSection(reader, parent, level);
        }

        // Thematic break: '''
        if (THEMATIC_BREAK.matcher(line).matches()) {
            reader.readLine();
            return Block.thematicBreak();
        }

        // Page break: <<<
        if (PAGE_BREAK.matcher(line).matches()) {
            reader.readLine();
            return Block.pageBreak();
        }

        // Block image macro
        Matcher imageMatch = BLOCK_IMAGE.matcher(line);
        if (imageMatch.matches()) {
            reader.readLine();
            Block image = new Block(Context.IMAGE, ContentModel.EMPTY);
            image.attributes().put("target", imageMatch.group(1));
            String attrs = imageMatch.group(2);
            if (!attrs.isEmpty()) {
                String[] parts = attrs.split(",", 3);
                if (parts.length > 0 && !parts[0].isEmpty()) image.attributes().put("alt", parts[0]);
                if (parts.length > 1 && !parts[1].isEmpty()) image.attributes().put("width", parts[1]);
                if (parts.length > 2 && !parts[2].isEmpty()) image.attributes().put("height", parts[2]);
            }
            return image;
        }

        // Block video macro
        Matcher videoMatch = BLOCK_VIDEO.matcher(line);
        if (videoMatch.matches()) {
            reader.readLine();
            Block video = new Block(Context.VIDEO, ContentModel.EMPTY);
            video.attributes().put("target", videoMatch.group(1));
            return video;
        }

        // Block audio macro
        Matcher audioMatch = BLOCK_AUDIO.matcher(line);
        if (audioMatch.matches()) {
            reader.readLine();
            Block audio = new Block(Context.AUDIO, ContentModel.EMPTY);
            audio.attributes().put("target", audioMatch.group(1));
            return audio;
        }

        // TOC macro
        if (TOC_MACRO.matcher(line).matches()) {
            reader.readLine();
            return new Block(Context.TOC, ContentModel.EMPTY);
        }

        // Comment block
        if (COMMENT_DELIM.matcher(line).matches()) {
            String delim = reader.readLine();
            reader.readLinesUntil(l -> l.equals(delim));
            if (reader.hasMoreLines()) reader.readLine(); // consume closing
            return null; // comments are discarded
        }

        // Delimited blocks
        if (LISTING_DELIM.matcher(line).matches() || FENCED_DELIM.matcher(line).matches()) {
            return parseDelimitedBlock(reader, line, Context.LISTING, ContentModel.VERBATIM, metadata);
        }
        if (LITERAL_DELIM.matcher(line).matches()) {
            return parseDelimitedBlock(reader, line, Context.LITERAL, ContentModel.VERBATIM, metadata);
        }
        if (SIDEBAR_DELIM.matcher(line).matches()) {
            return parseDelimitedCompoundBlock(reader, line, Context.SIDEBAR, metadata);
        }
        if (EXAMPLE_DELIM.matcher(line).matches()) {
            return parseExampleBlock(reader, line, metadata);
        }
        if (QUOTE_DELIM.matcher(line).matches()) {
            return parseQuoteBlock(reader, line, metadata);
        }
        if (PASS_DELIM.matcher(line).matches()) {
            return parseDelimitedBlock(reader, line, Context.PASS, ContentModel.RAW, metadata);
        }
        if (OPEN_DELIM.matcher(line).matches()) {
            return parseOpenBlock(reader, line, metadata);
        }

        // Table
        if (TABLE_DELIM.matcher(line).matches()) {
            return parseTable(reader, line);
        }

        // Lists
        if (ULIST_ITEM.matcher(line).matches()) {
            return parseUnorderedList(reader, parent);
        }
        if (OLIST_ITEM.matcher(line).matches()) {
            return parseOrderedList(reader, parent);
        }
        Matcher dlistMatch = DLIST_ITEM.matcher(line);
        if (dlistMatch.matches() && !line.startsWith("::") && !line.contains("://")) {
            return parseDescriptionList(reader, parent);
        }

        // Admonition paragraph: NOTE: text
        Matcher admMatch = ADMONITION_PARA.matcher(line);
        if (admMatch.matches()) {
            reader.readLine();
            String label = admMatch.group(1);
            String text = admMatch.group(2);
            // Read continuation lines
            List<String> lines = new ArrayList<>();
            lines.add(text);
            while (reader.hasMoreLines()) {
                String next = reader.peekLine();
                if (next == null || next.isEmpty()) break;
                if (isBlockStart(next)) break;
                lines.add(reader.readLine());
            }
            return Block.admonition(label, lines.toArray(new String[0]));
        }

        // Literal paragraph (indented)
        if (INDENTED_LINE.matcher(line).matches() && metadata.style == null) {
            List<String> lines = new ArrayList<>();
            while (reader.hasMoreLines()) {
                String l = reader.peekLine();
                if (l == null || l.isEmpty() || !INDENTED_LINE.matcher(l).matches()) break;
                lines.add(reader.readLine());
            }
            return Block.literal(lines.toArray(new String[0]));
        }

        // Styled paragraph (block style changes context)
        if (metadata.style != null) {
            Context styledContext = resolveStyledContext(metadata.style);
            if (styledContext != null && styledContext != Context.PARAGRAPH) {
                ContentModel cm = contentModelFor(styledContext);
                Block block = new Block(styledContext, cm);
                if (ADMONITION_LABELS.contains(metadata.style.toUpperCase())) {
                    block = Block.admonition(metadata.style.toUpperCase());
                    block.setSourceLines(reader.readParagraphLines());
                } else {
                    block.setSourceLines(reader.readParagraphLines());
                }
                block.setStyle(metadata.style);
                return block;
            }
        }

        // Default: paragraph
        return parseParagraph(reader);
    }

    private static Section parseSection(Reader reader, StructuralNode parent, int level) {
        String line = reader.readLine();
        Matcher m = SECTION_TITLE.matcher(line);
        m.matches();
        String title = m.group(2).trim();

        Section section = new Section(level);
        section.setTitle(title);

        // Generate ID from title
        String id = generateId(title);
        section.setId(id);

        // Count sibling index
        long siblingCount = parent.blocks().stream().filter(b -> b instanceof Section).count();
        section.setIndex((int) siblingCount);

        // Parse blocks until next section of same or higher level
        BlockMetadata metadata = new BlockMetadata();
        while (reader.hasMoreLines()) {
            reader.skipBlankLines();
            if (!reader.hasMoreLines()) break;

            String nextLine = reader.peekLine();
            if (nextLine == null) break;

            // Check for next section at same or higher level
            Matcher nextSection = SECTION_TITLE.matcher(nextLine);
            if (nextSection.matches()) {
                int nextLevel = nextSection.group(1).length() - 1;
                if (nextLevel <= level) {
                    break; // End of this section
                }
            }

            // Skip comments
            if (LINE_COMMENT.matcher(nextLine).matches()) {
                reader.readLine();
                continue;
            }

            // Block title
            Matcher titleMatch = BLOCK_TITLE.matcher(nextLine);
            if (titleMatch.matches() && !OLIST_ITEM.matcher(nextLine).matches()) {
                metadata.title = titleMatch.group(1);
                reader.readLine();
                continue;
            }

            // Block anchor
            Matcher anchorMatch = BLOCK_ANCHOR.matcher(nextLine);
            if (anchorMatch.matches()) {
                metadata.id = anchorMatch.group(1);
                reader.readLine();
                continue;
            }

            // Block attribute list
            Matcher attrListMatch = BLOCK_ATTR_LIST.matcher(nextLine);
            if (attrListMatch.matches() && !isTableDelimiter(nextLine)) {
                parseBlockAttributeList(attrListMatch.group(1), metadata);
                reader.readLine();
                continue;
            }

            StructuralNode block = parseBlock(reader, section, metadata);
            if (block != null) {
                applyMetadata(block, metadata);
                section.addBlock(block);
            }
            metadata = new BlockMetadata();
        }

        return section;
    }

    private static Block parseParagraph(Reader reader) {
        List<String> lines = reader.readParagraphLines();
        if (lines.isEmpty()) return null;
        return Block.paragraph(lines.toArray(new String[0]));
    }

    private static Block parseDelimitedBlock(Reader reader, String openDelim, Context context,
                                              ContentModel contentModel, BlockMetadata metadata) {
        // Handle masquerading: declared style may change context
        Context resolvedContext = context;
        ContentModel resolvedModel = contentModel;
        if (metadata.style != null) {
            Context styledCtx = resolveStyledContext(metadata.style);
            if (styledCtx != null) {
                resolvedContext = styledCtx;
                resolvedModel = contentModelFor(styledCtx);
            }
        }

        String delimiter = reader.readLine(); // consume opening
        List<String> content = reader.readLinesUntil(l -> l.equals(delimiter));
        if (reader.hasMoreLines()) reader.readLine(); // consume closing delimiter

        // Strip leading/trailing blank lines
        while (!content.isEmpty() && content.getFirst().isEmpty()) content.removeFirst();
        while (!content.isEmpty() && content.getLast().isEmpty()) content.removeLast();

        Block block = new Block(resolvedContext, resolvedModel);
        block.setSourceLines(content);

        // For listing blocks with source style, copy language attribute
        if (resolvedContext == Context.LISTING && metadata.style != null
                && metadata.style.equalsIgnoreCase("source")) {
            block.setStyle("source");
            if (metadata.language != null) {
                block.attributes().put("language", metadata.language);
            }
        }

        return block;
    }

    private static Block parseDelimitedCompoundBlock(Reader reader, String openDelim, Context context,
                                                      BlockMetadata metadata) {
        String delimiter = reader.readLine();
        Block block = new Block(context, ContentModel.COMPOUND);
        parseBlocks(reader, block, delimiter);
        return block;
    }

    private static Block parseExampleBlock(Reader reader, String openDelim, BlockMetadata metadata) {
        // Example blocks can masquerade as admonitions
        if (metadata.style != null && ADMONITION_LABELS.contains(metadata.style.toUpperCase())) {
            String delimiter = reader.readLine();
            Block admonition = new Block(Context.ADMONITION, ContentModel.COMPOUND);
            admonition.setStyle(metadata.style.toUpperCase());
            admonition.attributes().put("name", metadata.style.toLowerCase());
            parseBlocks(reader, admonition, delimiter);
            return admonition;
        }
        return parseDelimitedCompoundBlock(reader, openDelim, Context.EXAMPLE, metadata);
    }

    private static Block parseQuoteBlock(Reader reader, String openDelim, BlockMetadata metadata) {
        // Quote blocks can masquerade as verse
        if (metadata.style != null && metadata.style.equalsIgnoreCase("verse")) {
            return parseDelimitedBlock(reader, openDelim, Context.VERSE, ContentModel.VERBATIM, metadata);
        }

        String delimiter = reader.readLine();
        Block block = new Block(Context.QUOTE, ContentModel.COMPOUND);
        // Attribution from metadata
        if (metadata.attribution != null) {
            block.attributes().put("attribution", metadata.attribution);
        }
        if (metadata.citetitle != null) {
            block.attributes().put("citetitle", metadata.citetitle);
        }
        parseBlocks(reader, block, delimiter);
        return block;
    }

    private static Block parseOpenBlock(Reader reader, String openDelim, BlockMetadata metadata) {
        // Open blocks can masquerade as many things
        Context context = Context.OPEN;
        ContentModel model = ContentModel.COMPOUND;
        if (metadata.style != null) {
            Context styledCtx = resolveStyledContext(metadata.style);
            if (styledCtx != null) {
                context = styledCtx;
                model = contentModelFor(styledCtx);
            }
        }

        if (model == ContentModel.COMPOUND) {
            String delimiter = reader.readLine();
            Block block = new Block(context, ContentModel.COMPOUND);
            parseBlocks(reader, block, delimiter);
            return block;
        } else {
            return parseDelimitedBlock(reader, openDelim, context, model, metadata);
        }
    }

    private static Table parseTable(Reader reader, String openDelim) {
        String delimiter = reader.readLine(); // consume |===
        Table table = new Table();

        List<String> rawLines = reader.readLinesUntil(l -> l.equals(delimiter));
        if (reader.hasMoreLines()) reader.readLine(); // consume closing |===

        // First pass: determine column count from the first data line
        int colCount = 0;
        for (String line : rawLines) {
            if (!line.isEmpty() && line.startsWith("|") && !line.startsWith("|===")) {
                colCount = splitTableCells(line).length;
                break;
            }
        }
        if (colCount == 0) return table;

        // Parse table content
        boolean headerDone = false;
        Table.Row currentRow = null;
        List<Table.Row> allRows = new ArrayList<>();

        for (int i = 0; i < rawLines.size(); i++) {
            String line = rawLines.get(i);
            if (line.isEmpty()) {
                if (currentRow != null) {
                    allRows.add(currentRow);
                    currentRow = null;
                }
                if (!headerDone && !allRows.isEmpty()) {
                    // Empty line after first row(s) marks them as header
                    table.header().addAll(allRows);
                    allRows.clear();
                    headerDone = true;
                }
                continue;
            }

            // Parse cells from this line
            if (line.startsWith("|") && !line.startsWith("|===")) {
                String[] cellTexts = splitTableCells(line);
                for (String cellText : cellTexts) {
                    // Start a new row if we don't have one or the current one is full
                    if (currentRow == null || currentRow.cells().size() >= colCount) {
                        if (currentRow != null) {
                            allRows.add(currentRow);
                        }
                        currentRow = new Table.Row();
                    }
                    currentRow.addCell(new Table.Cell(cellText.trim()));
                }
            }
        }

        if (currentRow != null) {
            allRows.add(currentRow);
        }

        if (!headerDone && !allRows.isEmpty()) {
            table.body().addAll(allRows);
        } else {
            table.body().addAll(allRows);
        }

        for (int i = 0; i < colCount; i++) {
            table.columns().add(new Table.Column(i));
        }

        return table;
    }

    private static String[] splitTableCells(String line) {
        // Remove leading |
        if (line.startsWith("|")) {
            line = line.substring(1);
        }
        // Split on | not preceded by backslash
        return line.split("(?<!\\\\)\\|");
    }

    private static ListBlock parseUnorderedList(Reader reader, StructuralNode parent) {
        ListBlock list = ListBlock.unordered();
        String line = reader.peekLine();
        Matcher firstMatch = ULIST_ITEM.matcher(line);
        firstMatch.matches();
        int markerLen = firstMatch.group(1).length();
        String markerChar = firstMatch.group(1).substring(0, 1);

        while (reader.hasMoreLines()) {
            line = reader.peekLine();
            if (line == null) break;

            Matcher m = ULIST_ITEM.matcher(line);
            if (m.matches()) {
                int thisMarkerLen = m.group(1).length();
                if (thisMarkerLen < markerLen) break; // Back to parent level
                if (thisMarkerLen > markerLen) {
                    // Nested list - attach to last item
                    ListBlock nested = parseUnorderedList(reader, list);
                    if (!list.blocks().isEmpty()) {
                        list.blocks().getLast().addBlock(nested);
                    }
                    continue;
                }
                // Same level
                reader.readLine();
                ListItem item = new ListItem();
                item.setMarker(m.group(1));
                item.setText(m.group(2));

                // Read continuation lines
                readListItemContinuation(reader, item);

                list.addBlock(item);
            } else if (line.isEmpty()) {
                // Check if next non-blank line is still a list item at this level
                reader.skipBlankLines();
                if (reader.hasMoreLines()) {
                    String next = reader.peekLine();
                    if (next != null && ULIST_ITEM.matcher(next).matches()) {
                        Matcher nm = ULIST_ITEM.matcher(next);
                        nm.matches();
                        if (nm.group(1).length() == markerLen) continue;
                    }
                    if (next != null && LIST_CONTINUATION.matcher(next).matches()) continue;
                }
                break;
            } else if (LIST_CONTINUATION.matcher(line).matches()) {
                reader.readLine(); // consume +
                // Attach next block to last item
                if (!list.blocks().isEmpty() && reader.hasMoreLines()) {
                    ListItem lastItem = (ListItem) list.blocks().getLast();
                    reader.skipBlankLines();
                    BlockMetadata md = new BlockMetadata();
                    StructuralNode continued = parseBlock(reader, lastItem, md);
                    if (continued != null) {
                        applyMetadata(continued, md);
                        lastItem.addBlock(continued);
                    }
                }
            } else {
                break;
            }
        }

        return list;
    }

    private static ListBlock parseOrderedList(Reader reader, StructuralNode parent) {
        ListBlock list = ListBlock.ordered();
        String line = reader.peekLine();
        Matcher firstMatch = OLIST_ITEM.matcher(line);
        firstMatch.matches();
        int markerLen = firstMatch.group(1).length();

        while (reader.hasMoreLines()) {
            line = reader.peekLine();
            if (line == null) break;

            Matcher m = OLIST_ITEM.matcher(line);
            if (m.matches()) {
                int thisMarkerLen = m.group(1).length();
                if (thisMarkerLen < markerLen) break;
                if (thisMarkerLen > markerLen) {
                    ListBlock nested = parseOrderedList(reader, list);
                    if (!list.blocks().isEmpty()) {
                        list.blocks().getLast().addBlock(nested);
                    }
                    continue;
                }
                reader.readLine();
                ListItem item = new ListItem();
                item.setMarker(m.group(1));
                item.setText(m.group(2));

                readListItemContinuation(reader, item);

                list.addBlock(item);
            } else if (line.isEmpty()) {
                reader.skipBlankLines();
                if (reader.hasMoreLines()) {
                    String next = reader.peekLine();
                    if (next != null && OLIST_ITEM.matcher(next).matches()) {
                        Matcher nm = OLIST_ITEM.matcher(next);
                        nm.matches();
                        if (nm.group(1).length() == markerLen) continue;
                    }
                    if (next != null && LIST_CONTINUATION.matcher(next).matches()) continue;
                }
                break;
            } else if (LIST_CONTINUATION.matcher(line).matches()) {
                reader.readLine();
                if (!list.blocks().isEmpty() && reader.hasMoreLines()) {
                    ListItem lastItem = (ListItem) list.blocks().getLast();
                    reader.skipBlankLines();
                    BlockMetadata md = new BlockMetadata();
                    StructuralNode continued = parseBlock(reader, lastItem, md);
                    if (continued != null) {
                        applyMetadata(continued, md);
                        lastItem.addBlock(continued);
                    }
                }
            } else {
                break;
            }
        }

        return list;
    }

    private static ListBlock parseDescriptionList(Reader reader, StructuralNode parent) {
        ListBlock list = ListBlock.description();

        while (reader.hasMoreLines()) {
            String line = reader.peekLine();
            if (line == null || line.isEmpty()) {
                reader.skipBlankLines();
                if (reader.hasMoreLines()) {
                    String next = reader.peekLine();
                    if (next != null && DLIST_ITEM.matcher(next).matches()
                            && !next.startsWith("::") && !next.contains("://")) {
                        continue;
                    }
                }
                break;
            }

            Matcher m = DLIST_ITEM.matcher(line);
            if (m.matches() && !line.startsWith("::") && !line.contains("://")) {
                reader.readLine();
                ListItem item = new ListItem();
                item.terms().add(m.group(1).trim());
                String desc = m.group(3).trim();
                if (!desc.isEmpty()) {
                    item.setText(desc);
                } else {
                    // Description might be on next line
                    if (reader.hasMoreLines()) {
                        String next = reader.peekLine();
                        if (next != null && !next.isEmpty() && !DLIST_ITEM.matcher(next).matches()) {
                            item.setText(reader.readLine().trim());
                        }
                    }
                }
                list.addBlock(item);
            } else {
                break;
            }
        }

        return list;
    }

    private static void readListItemContinuation(Reader reader, ListItem item) {
        // Read additional paragraph lines that continue the list item text
        while (reader.hasMoreLines()) {
            String next = reader.peekLine();
            if (next == null || next.isEmpty()) break;
            if (ULIST_ITEM.matcher(next).matches()) break;
            if (OLIST_ITEM.matcher(next).matches()) break;
            if (LIST_CONTINUATION.matcher(next).matches()) break;
            if (isBlockStart(next)) break;
            // Continue paragraph text
            item.setText(item.text() + " " + reader.readLine().trim());
        }
    }

    private static boolean isBlockStart(String line) {
        return SECTION_TITLE.matcher(line).matches()
                || LISTING_DELIM.matcher(line).matches()
                || FENCED_DELIM.matcher(line).matches()
                || LITERAL_DELIM.matcher(line).matches()
                || SIDEBAR_DELIM.matcher(line).matches()
                || EXAMPLE_DELIM.matcher(line).matches()
                || QUOTE_DELIM.matcher(line).matches()
                || PASS_DELIM.matcher(line).matches()
                || OPEN_DELIM.matcher(line).matches()
                || TABLE_DELIM.matcher(line).matches()
                || THEMATIC_BREAK.matcher(line).matches()
                || PAGE_BREAK.matcher(line).matches()
                || BLOCK_IMAGE.matcher(line).matches();
    }

    private static boolean isTableDelimiter(String line) {
        return TABLE_DELIM.matcher(line).matches();
    }

    private static void parseBlockAttributeList(String attrs, BlockMetadata metadata) {
        if (attrs.isEmpty()) return;

        // Parse shorthand: [#id.role1.role2%option]
        // and positional: [style,pos2,pos3]
        // and named: [key=value,key2=value2]

        // First check for shorthand ID/role/option syntax
        if (attrs.startsWith("#") || attrs.startsWith(".") || attrs.startsWith("%")) {
            parseShorthandAttrs(attrs, metadata);
            return;
        }

        String[] parts = splitAttributeList(attrs);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (part.isEmpty()) continue;

            // Named attribute: key=value
            int eqIdx = part.indexOf('=');
            if (eqIdx > 0 && !part.startsWith("\"")) {
                String key = part.substring(0, eqIdx).trim();
                String value = part.substring(eqIdx + 1).trim();
                // Remove quotes
                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                if (key.equals("id")) metadata.id = value;
                else if (key.equals("role")) metadata.roles.add(value);
                else if (key.equals("options") || key.equals("opts")) {
                    metadata.options.addAll(List.of(value.split(",")));
                } else {
                    metadata.namedAttrs.put(key, value);
                }
                continue;
            }

            // Check for shorthand in positional
            if (part.contains("#") || part.startsWith(".") || part.startsWith("%")) {
                parseShorthandAttrs(part, metadata);
                continue;
            }

            // Positional attributes
            if (i == 0) {
                // First positional = style
                metadata.style = part;
                // For source blocks, check for language in second position
                if (part.equalsIgnoreCase("source") && parts.length > 1) {
                    metadata.language = parts[1].trim();
                }
                // For quote/verse blocks, check attribution/citetitle
                if ((part.equalsIgnoreCase("quote") || part.equalsIgnoreCase("verse")) && parts.length > 1) {
                    metadata.attribution = parts[1].trim();
                    if (parts.length > 2) metadata.citetitle = parts[2].trim();
                }
            }
        }
    }

    private static void parseShorthandAttrs(String attrs, BlockMetadata metadata) {
        // Parse: style#id.role1.role2%option1%option2
        StringBuilder current = new StringBuilder();
        char mode = 's'; // s=style, #=id, .=role, %=option

        for (int i = 0; i < attrs.length(); i++) {
            char c = attrs.charAt(i);
            if (c == '#' || c == '.' || c == '%') {
                // Flush current
                String val = current.toString().trim();
                if (!val.isEmpty()) {
                    switch (mode) {
                        case 's' -> metadata.style = val;
                        case '#' -> metadata.id = val;
                        case '.' -> metadata.roles.add(val);
                        case '%' -> metadata.options.add(val);
                    }
                }
                current = new StringBuilder();
                mode = c;
            } else {
                current.append(c);
            }
        }
        // Flush last
        String val = current.toString().trim();
        if (!val.isEmpty()) {
            switch (mode) {
                case 's' -> metadata.style = val;
                case '#' -> metadata.id = val;
                case '.' -> metadata.roles.add(val);
                case '%' -> metadata.options.add(val);
            }
        }
    }

    private static String[] splitAttributeList(String attrs) {
        // Split on commas, respecting quoted strings
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < attrs.length(); i++) {
            char c = attrs.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
                current.append(c);
            } else if (c == ',' && !inQuotes) {
                parts.add(current.toString());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts.toArray(new String[0]);
    }

    private static void applyMetadata(StructuralNode block, BlockMetadata metadata) {
        if (metadata.title != null) block.setTitle(metadata.title);
        if (metadata.id != null) block.setId(metadata.id);
        if (metadata.style != null && block.style() == null) block.setStyle(metadata.style);
        block.roles().addAll(metadata.roles);
        for (String opt : metadata.options) {
            block.attributes().put("%" + opt, "");
        }
        block.attributes().putAll(metadata.namedAttrs);
    }

    static String generateId(String title) {
        return "_" + title.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "_");
    }

    private static Context resolveStyledContext(String style) {
        if (style == null) return null;
        String upper = style.toUpperCase();
        if (ADMONITION_LABELS.contains(upper)) return Context.ADMONITION;
        return switch (style.toLowerCase()) {
            case "listing" -> Context.LISTING;
            case "literal" -> Context.LITERAL;
            case "source" -> Context.LISTING;
            case "example" -> Context.EXAMPLE;
            case "quote" -> Context.QUOTE;
            case "verse" -> Context.VERSE;
            case "sidebar" -> Context.SIDEBAR;
            case "open" -> Context.OPEN;
            case "pass" -> Context.PASS;
            case "stem", "latexmath", "asciimath" -> Context.PASS;
            case "abstract", "partintro" -> Context.OPEN;
            case "comment" -> null;
            default -> null;
        };
    }

    private static ContentModel contentModelFor(Context context) {
        return switch (context) {
            case DOCUMENT, SECTION, PREAMBLE, SIDEBAR, EXAMPLE, OPEN, QUOTE -> ContentModel.COMPOUND;
            case PARAGRAPH -> ContentModel.SIMPLE;
            case LISTING, LITERAL, VERSE -> ContentModel.VERBATIM;
            case PASS -> ContentModel.RAW;
            case TABLE -> ContentModel.TABLE;
            case ADMONITION -> ContentModel.SIMPLE;
            default -> ContentModel.EMPTY;
        };
    }

    /**
     * Temporary metadata holder accumulated from block title, anchor, and attribute list lines.
     */
    private static class BlockMetadata {
        String title;
        String id;
        String style;
        String language;
        String attribution;
        String citetitle;
        List<String> roles = new ArrayList<>();
        List<String> options = new ArrayList<>();
        Map<String, String> namedAttrs = new LinkedHashMap<>();
    }
}
