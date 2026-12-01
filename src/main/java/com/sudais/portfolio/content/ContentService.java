package com.sudais.portfolio.content;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class ContentService {
    private static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\R(.*?)\\R---(?:\\R|\\z)", Pattern.DOTALL);
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:[_-][a-z0-9]+)*");
    private static final Comparator<ContentEntry> NEWEST_FIRST = Comparator
            .comparing(ContentEntry::date).reversed().thenComparing(ContentEntry::slug);

    private final List<ContentEntry> projects;
    private final List<ContentEntry> posts;

    public ContentService(ResourcePatternResolver resources) throws IOException {
        projects = load(resources, "projects");
        posts = load(resources, "blog");
    }

    public List<ContentEntry> projects() {
        return projects;
    }

    public List<ContentEntry> posts() {
        return posts;
    }

    public List<ContentEntry> projects(String query) {
        return search(projects, query);
    }

    public List<ContentEntry> posts(String query) {
        return search(posts, query);
    }

    public Optional<ContentEntry> project(String slug) {
        return find(projects, slug);
    }

    public Optional<ContentEntry> post(String slug) {
        return find(posts, slug);
    }

    private static List<ContentEntry> load(ResourcePatternResolver resources, String section) throws IOException {
        Resource[] files = resources.getResources("classpath:/content/" + section + "/*.md");
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        List<ContentEntry> entries = new ArrayList<>(files.length);
        for (Resource resource : files) {
            entries.add(read(resource, section, yaml, resources));
        }
        return entries.stream().sorted(NEWEST_FIRST).toList();
    }

    private static ContentEntry read(Resource resource, String section, Yaml yaml,
                                     ResourcePatternResolver resources) throws IOException {
        try (InputStream input = resource.getInputStream()) {
            String filename = resource.getFilename();
            String slug = filename.substring(0, filename.length() - ".md".length());
            if (!SLUG.matcher(slug).matches()) {
                throw new IllegalArgumentException("Filename must use lowercase letters, numbers, dashes, or underscores");
            }
            String markdown = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            var frontMatter = FRONT_MATTER.matcher(markdown);
            if (!frontMatter.find() || !(yaml.load(frontMatter.group(1)) instanceof Map<?, ?> metadata)) {
                throw new IllegalArgumentException("Missing YAML front matter");
            }

            var rendered = MarkdownRenderer.render(markdown.substring(frontMatter.end()));
            String url = "/" + section + "/" + slug;
            String coverUrl = "/images" + url + "/cover.jpg";
            String cardCoverUrl = "/images" + url + "/card.jpg";
            return new ContentEntry(
                    slug,
                    requiredText(metadata, "title"),
                    requiredText(metadata, "description"),
                    "blog".equals(section) ? requiredText(metadata, "author") : optionalText(metadata, "author"),
                    publicationDate(metadata),
                    externalUrl(metadata, "website"),
                    externalUrl(metadata, "github"),
                    tags(metadata),
                    coverUrl,
                    resources.getResource("classpath:/static" + cardCoverUrl).exists() ? cardCoverUrl : coverUrl,
                    rendered.html(),
                    rendered.toc(),
                    url
            );
        } catch (RuntimeException exception) {
            throw new IOException("Could not load content from " + resource.getDescription(), exception);
        }
    }

    private static String requiredText(Map<?, ?> metadata, String field) {
        String value = optionalText(metadata, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException("Missing " + field);
        }
        return value;
    }

    private static String optionalText(Map<?, ?> metadata, String field) {
        Object value = metadata.get(field);
        if (value == null) {
            return "";
        }
        if (value instanceof String text) {
            return text.strip();
        }
        throw new IllegalArgumentException("Expected a string for " + field);
    }

    private static LocalDate publicationDate(Map<?, ?> metadata) {
        if (metadata.get("date") instanceof Date date) {
            return date.toInstant().atOffset(ZoneOffset.UTC).toLocalDate();
        }
        return LocalDate.parse(requiredText(metadata, "date"));
    }

    private static String externalUrl(Map<?, ?> metadata, String field) {
        String value = optionalText(metadata, field);
        if (value.isEmpty()) {
            return value;
        }
        URI uri = URI.create(value);
        if (uri.getHost() == null || uri.getUserInfo() != null
                || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("Expected an HTTP or HTTPS URL for " + field);
        }
        return value;
    }

    private static List<String> tags(Map<?, ?> metadata) {
        Object value = metadata.get("tags");
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> items)) {
            throw new IllegalArgumentException("Expected a list of tags");
        }
        return items.stream().map(item -> {
            if (item instanceof Map<?, ?> tag) {
                return requiredText(tag, "label");
            }
            if (item instanceof String label && !label.isBlank()) {
                return label.strip();
            }
            throw new IllegalArgumentException("Expected a tag label");
        }).toList();
    }

    private static Optional<ContentEntry> find(List<ContentEntry> entries, String slug) {
        return entries.stream().filter(entry -> entry.slug().equals(slug)).findFirst();
    }

    private static List<ContentEntry> search(List<ContentEntry> entries, String query) {
        if (query == null || query.isBlank()) {
            return entries;
        }
        String[] keywords = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        return entries.stream().filter(entry -> {
            String searchable = String.join(" ", entry.title(), entry.description(), entry.author(),
                    String.join(" ", entry.tags())).toLowerCase(Locale.ROOT);
            return Arrays.stream(keywords).allMatch(searchable::contains);
        }).toList();
    }
}
