package com.sudais.portfolio.content;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ContentServiceTest {
    @Test
    void loadsMarkdownByLegacySlugWithStableAnchors() throws IOException {
        var content = new ContentService(new PathMatchingResourcePatternResolver());
        var project = content.project("eco_marketplace").orElseThrow();
        var post = content.post("hello-world").orElseThrow();

        assertThat(project.url()).isEqualTo("/projects/eco_marketplace");
        assertThat(project.coverUrl()).isEqualTo("/images/projects/eco_marketplace/cover.jpg");
        assertThat(project.date()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(project.toc()).contains(new ContentEntry.Heading("frontend--ui", "Frontend & UI", 3));
        assertThat(project.html()).contains("<h3 id=\"frontend--ui\">Frontend &amp; UI</h3>");
        assertThat(post.url()).isEqualTo("/blog/hello-world");
        assertThat(post.html()).contains("class=\"language-java\"");
        assertThat(content.projects("fLuTtEr Firebase")).contains(project);
        assertThat(content.project("../hello-world")).isEmpty();
    }

    @Test
    void escapesRawMarkupAndSanitizesLinks() {
        var rendered = MarkdownRenderer.render("""
                ## Heading
                ## Heading

                [Suspicious link](javascript:alert%281%29)

                <script>alert('test')</script>

                | Title | Value |
                | ----- | ----- |
                | One   | Two   |
                """);

        assertThat(rendered.toc()).extracting(ContentEntry.Heading::id)
                .containsExactly("heading", "heading-1");
        assertThat(rendered.html()).contains("&lt;script&gt;", "<table>")
                .doesNotContain("<script>", "javascript:");
    }
}
