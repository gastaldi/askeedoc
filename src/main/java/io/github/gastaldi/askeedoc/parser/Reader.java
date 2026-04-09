package io.github.gastaldi.askeedoc.parser;

import java.util.*;

/**
 * Line-oriented reader for AsciiDoc source text.
 * Normalizes lines (strips trailing whitespace, forces UTF-8).
 */
public class Reader {

    private final List<String> lines;
    private int cursor;

    public Reader(String source) {
        this.lines = normalize(source);
        this.cursor = 0;
    }

    public Reader(List<String> lines) {
        this.lines = new ArrayList<>(lines);
        this.cursor = 0;
    }

    private static List<String> normalize(String source) {
        if (source == null || source.isEmpty()) {
            return new ArrayList<>();
        }
        String[] rawLines = source.split("\r?\n", -1);
        List<String> result = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            result.add(line.stripTrailing());
        }
        // Remove trailing empty line if present (artifact of split)
        while (!result.isEmpty() && result.getLast().isEmpty()) {
            result.removeLast();
        }
        return result;
    }

    /** Whether there are more lines to read. */
    public boolean hasMoreLines() {
        return cursor < lines.size();
    }

    /** Peek at the next line without consuming it. Returns null if no more lines. */
    public String peekLine() {
        return hasMoreLines() ? lines.get(cursor) : null;
    }

    /** Read and consume the next line. Returns null if no more lines. */
    public String readLine() {
        return hasMoreLines() ? lines.get(cursor++) : null;
    }

    /** Push a line back (unreads it). */
    public void pushBack() {
        if (cursor > 0) cursor--;
    }

    /** Skip blank lines, returning the number skipped. */
    public int skipBlankLines() {
        int count = 0;
        while (hasMoreLines() && lines.get(cursor).isEmpty()) {
            cursor++;
            count++;
        }
        return count;
    }

    /** Skip comment lines (starting with //). */
    public void skipCommentLines() {
        while (hasMoreLines()) {
            String line = peekLine();
            if (line.startsWith("//") && !line.startsWith("////")) {
                readLine();
            } else {
                break;
            }
        }
    }

    /**
     * Read lines until the predicate returns true for a line.
     * The terminating line is NOT consumed.
     */
    public List<String> readLinesUntil(java.util.function.Predicate<String> terminator) {
        List<String> result = new ArrayList<>();
        while (hasMoreLines()) {
            String line = peekLine();
            if (terminator.test(line)) {
                break;
            }
            result.add(readLine());
        }
        return result;
    }

    /**
     * Read lines until an empty line or end of input.
     */
    public List<String> readParagraphLines() {
        List<String> result = new ArrayList<>();
        while (hasMoreLines()) {
            String line = peekLine();
            if (line.isEmpty()) break;
            result.add(readLine());
        }
        return result;
    }

    /** Current line number (1-based). */
    public int lineNumber() {
        return cursor + 1;
    }

    /** Total number of lines. */
    public int size() {
        return lines.size();
    }
}
