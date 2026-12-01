package com.sudais.portfolio.content;

import java.time.LocalDate;
import java.util.List;

public record ContentEntry(
        String slug,
        String title,
        String description,
        String author,
        LocalDate date,
        String website,
        String github,
        List<String> tags,
        String coverUrl,
        String cardCoverUrl,
        String html,
        List<Heading> toc,
        String url
) {
    public record Heading(String id, String text, int level) {}
}
