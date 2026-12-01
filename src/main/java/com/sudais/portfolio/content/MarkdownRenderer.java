package com.sudais.portfolio.content;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.Heading;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class MarkdownRenderer {
    private static final Extension TABLES = TablesExtension.create();
    private static final Parser PARSER = Parser.builder().extensions(List.of(TABLES)).build();
    private static final Pattern SLUG_PUNCTUATION = Pattern.compile("[^\\p{L}\\p{M}\\p{N}_ -]");

    private MarkdownRenderer() {}

    static RenderedMarkdown render(String markdown) {
        Node document = PARSER.parse(markdown);
        Map<Node, String> headingIds = new IdentityHashMap<>();
        Set<String> usedIds = new HashSet<>();
        List<ContentEntry.Heading> tableOfContents = new ArrayList<>();

        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Heading heading) {
                String label = plainText(heading);
                String baseId = SLUG_PUNCTUATION.matcher(label.toLowerCase(Locale.ROOT))
                        .replaceAll("")
                        .strip()
                        .replace(' ', '-');
                if (baseId.isEmpty()) {
                    baseId = "section";
                }
                String id = baseId;
                for (int suffix = 1; !usedIds.add(id); suffix++) {
                    id = baseId + "-" + suffix;
                }
                headingIds.put(heading, id);
                tableOfContents.add(new ContentEntry.Heading(id, label, heading.getLevel()));
            }
        });

        HtmlRenderer renderer = HtmlRenderer.builder()
                .extensions(List.of(TABLES))
                .escapeHtml(true)
                .sanitizeUrls(true)
                .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                    if (headingIds.containsKey(node)) {
                        attributes.put("id", headingIds.get(node));
                    }
                })
                .build();
        return new RenderedMarkdown(renderer.render(document), List.copyOf(tableOfContents));
    }

    private static String plainText(Node root) {
        StringBuilder label = new StringBuilder();
        root.accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                label.append(text.getLiteral());
            }

            @Override
            public void visit(Code code) {
                label.append(code.getLiteral());
            }

            @Override
            public void visit(SoftLineBreak lineBreak) {
                label.append(' ');
            }
        });
        return label.toString().strip();
    }

    record RenderedMarkdown(String html, List<ContentEntry.Heading> toc) {}
}
