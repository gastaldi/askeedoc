# Askeedoc

The easiest AsciiDoc parser and converter for Java.

Parse AsciiDoc into a DOM, traverse it, and convert to HTML or PDF -- all in one line. Zero external dependencies.

## Quick Start

Add the dependency to your `pom.xml`:

```xml
<dependency>
  <groupId>io.github.gastaldi</groupId>
  <artifactId>askeedoc</artifactId>
  <version>1.0-SNAPSHOT</version>
</dependency>
```

### Convert to HTML

```java
String html = Askeedoc.toHtml("= Hello\n\nWorld");
```

### Convert to PDF

```java
Askeedoc.toPdf("= Hello\n\nWorld", Path.of("output.pdf"));
```

### Convert a file

```java
String html = Askeedoc.toHtml(Path.of("document.adoc"));
Askeedoc.toPdf(Path.of("document.adoc"), Path.of("output.pdf"));
```

That's it. Three static methods cover the most common use cases.

## Working with the DOM

Parse into a `Document` and inspect it programmatically:

```java
Document doc = Askeedoc.parse("""
    = My Document
    John Doe <john@example.com>
    :toc:
    :source-highlighter: rouge

    == Introduction

    This is the *first* section.

    == Getting Started

    Follow these steps:

    . Clone the repo
    . Run `mvn install`
    . Enjoy
    """);

// Document metadata
doc.doctitle();              // "My Document"
doc.author().fullName();     // "John Doe"
doc.author().email();        // "john@example.com"
doc.headerAttr("toc");       // ""

// Sections
List<Section> sections = doc.sections();
sections.get(0).title();     // "Introduction"
sections.get(0).level();     // 1
sections.get(0).id();        // "_introduction"

// Convert anytime
String html = doc.toHtml();
doc.toPdf(Path.of("output.pdf"));
```

### Finding nodes

```java
// Find all sections (recursively)
List<Section> all = doc.findAll(Section.class);

// Find the first table
Optional<Table> table = doc.findFirst(Table.class);

// Stream all blocks depth-first
long paragraphs = doc.stream()
    .filter(b -> b.context() == Context.PARAGRAPH)
    .count();
```

### Every node has a context

The `Context` enum identifies the type of any block:

```java
for (StructuralNode block : doc.blocks()) {
    switch (block.context()) {
        case SECTION   -> System.out.println("Section: " + block.title());
        case PARAGRAPH -> System.out.println("Paragraph: " + block.source());
        case LISTING   -> System.out.println("Code: " + block.source());
        case TABLE     -> System.out.println("Table with " + ((Table) block).columns().size() + " cols");
        case ULIST     -> System.out.println("Unordered list");
        case ADMONITION -> System.out.println(block.style() + ": " + block.source());
        default        -> System.out.println(block.context());
    }
}
```

## HTML output options

### Standalone document (default)

Produces a complete HTML page with `<!DOCTYPE html>`, `<head>`, embedded stylesheet, and `<body>`:

```java
String html = Askeedoc.toHtml("= Title\n\nContent");
```

### Body-only fragment

For embedding in an existing page or template:

```java
String fragment = Askeedoc.toHtmlBody("= Title\n\nContent");
// Returns just the content -- no <html>, <head>, or <body> tags
```

### Using the converter directly

```java
HtmlConverter converter = new HtmlConverter().standalone(false);
String html = converter.convert(doc);
```

## PDF output

Generate PDFs with no external dependencies:

```java
// Write to file
Askeedoc.toPdf("= Report\n\n== Summary\n\nAll systems operational.", Path.of("report.pdf"));

// Get raw bytes (useful for HTTP responses)
byte[] bytes = Askeedoc.toPdfBytes("= Invoice\n\n|===\n| Item | Price\n\n| Widget | $9.99\n|===");
```

The built-in PDF converter produces clean A4 documents with Helvetica/Courier fonts, proper word-wrapping, code block backgrounds, tables, lists, and automatic page breaks.

## Supported AsciiDoc features

### Document structure

```asciidoc
= Document Title
Author Name <author@example.com>
:attribute-name: value

== Section Level 1

=== Section Level 2

==== Section Level 3
```

### Text formatting

| AsciiDoc | Renders as |
|---|---|
| `*bold*` | **bold** |
| `_italic_` | *italic* |
| `` `monospace` `` | `monospace` |
| `**unconstr**ained` | **unconstr**ained |
| `^super^script` | superscript |
| `~sub~script` | subscript |
| `#highlighted#` | highlighted |

### Links and cross-references

```asciidoc
https://example.com[Link text]
link:https://example.com[Link text]
<<section-id,Section title>>
image:icon.png[Alt text]
```

### Lists

```asciidoc
* Unordered item
* Another item
** Nested item

. Ordered item
. Another item
.. Nested item

Term:: Definition
Another term:: Another definition
```

### Code blocks

````asciidoc
[source,java]
----
public class Hello {
    public static void main(String[] args) {
        System.out.println("Hello!");
    }
}
----
````

### Tables

```asciidoc
|===
| Name | Language | Year

| Java | JVM | 1995
| Kotlin | JVM | 2011
| Scala | JVM | 2004
|===
```

### Admonitions

```asciidoc
NOTE: This is a note.

TIP: This is a tip.

WARNING: Be careful.

[IMPORTANT]
====
This is a block admonition.
It can contain multiple paragraphs.
====
```

### Other blocks

```asciidoc
// Sidebar
****
Sidebar content here.
****

// Quote with attribution
[quote,Albert Einstein]
____
Imagination is more important than knowledge.
____

// Example
====
This is an example block.
====

// Literal (preserves formatting)
....
Literal text
  preserved spacing
....

// Passthrough (raw output)
++++
<div class="custom">Raw HTML</div>
++++

// Thematic break
'''

// Page break
<<<
```

### Block metadata

```asciidoc
.Block title
[#my-id.my-role]
----
Code with a title, ID, and role.
----

[[anchor-id]]
Paragraph with an anchor.
```

### Attribute references

```asciidoc
= Title
:product: Askeedoc
:version: 1.0

Welcome to {product} version {version}.
```

## DOM class hierarchy

```
Node                         -- base class (id, roles, attributes)
  StructuralNode             -- block-level (title, blocks, sourceLines, findAll, stream)
    Document                 -- root (doctitle, author, headerAttributes, toHtml, toPdf)
    Section                  -- section (level, index, sectname)
    Block                    -- generic block (paragraph, listing, literal, admonition, ...)
    ListBlock                -- list container (ordered, unordered, description)
    ListItem                 -- list item (text, marker, terms)
    Table                    -- table (columns, header, body, footer)
      Table.Column           -- column definition
      Table.Row              -- row
      Table.Cell             -- cell
```

## Requirements

- Java 17+
- No runtime dependencies

## Building

```sh
mvn clean install
```

## License

Apache License 2.0
