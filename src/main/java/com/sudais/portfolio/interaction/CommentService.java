package com.sudais.portfolio.interaction;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Image;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CommentService {
    static final int MAX_BODY_LENGTH = 4000;
    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm 'UTC'", Locale.ENGLISH);
    private static final Parser MARKDOWN = Parser.builder().build();
    private static final HtmlRenderer COMMENT_HTML = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .softbreak("<br>\n")
            .build();

    private final JdbcClient jdbc;

    CommentService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Discussion view(String slug, Authentication authentication) {
        return view(slug, authentication, "newest");
    }

    public Discussion view(String slug, Authentication authentication, String requestedOrder) {
        String order = "oldest".equals(requestedOrder) ? "oldest" : "newest";
        Visitor visitor = Visitor.from(authentication);
        var comments = jdbc.sql("""
                SELECT c.id, c.parent_id, c.author_key, c.author_name, c.author_handle,
                       c.body, c.created_at, c.edited_at, c.deleted_at,
                       COALESCE((SELECT COUNT(*) FROM portfolio_comment_reaction r
                                 WHERE r.comment_id = c.id AND r.reaction = 1), 0) AS likes,
                       COALESCE((SELECT COUNT(*) FROM portfolio_comment_reaction r
                                 WHERE r.comment_id = c.id AND r.reaction = -1), 0) AS dislikes,
                       COALESCE((SELECT r.reaction FROM portfolio_comment_reaction r
                                 WHERE r.comment_id = c.id AND r.actor_key = :viewer), 0) AS viewer_reaction
                FROM portfolio_comment c
                WHERE c.post_slug = :slug
                ORDER BY c.created_at, c.id
                """)
                .param("slug", slug)
                .param("viewer", visitor == null ? "" : visitor.key())
                .query((rs, rowNum) -> readComment(rs, visitor))
                .list();

        Map<Long, List<Comment>> replies = new LinkedHashMap<>();
        TreeSet<String> handles = new TreeSet<>();
        int total = 0;
        for (Comment comment : comments) {
            if (!comment.deleted()) {
                handles.add(comment.handle());
                total++;
            }
            if (comment.parentId() != null && !comment.deleted()) {
                replies.computeIfAbsent(comment.parentId(), ignored -> new ArrayList<>()).add(comment);
            }
        }

        var threads = new ArrayList<>(comments.stream()
                .filter(comment -> comment.parentId() == null)
                .map(comment -> new Thread(comment, List.copyOf(replies.getOrDefault(comment.id(), List.of()))))
                .filter(thread -> !thread.comment().deleted() || !thread.replies().isEmpty())
                .toList());
        if (order.equals("newest")) {
            Collections.reverse(threads);
        }
        return new Discussion(List.copyOf(threads), List.copyOf(handles), total, order);
    }

    @Transactional
    public void post(String slug, Long parentId, String body, Authentication authentication) {
        Visitor visitor = requireVisitor(authentication);
        String text = validateBody(body);
        if (parentId != null) {
            StoredComment parent = lockComment(slug, parentId);
            if (parent.parentId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reply to the main comment in the thread.");
            }
        }

        jdbc.sql("""
                INSERT INTO portfolio_comment (post_slug, parent_id, author_key, author_name, author_handle, body)
                VALUES (:slug, :parentId, :author, :name, :handle, :body)
                """)
                .param("slug", slug)
                .param("parentId", parentId)
                .param("author", visitor.key())
                .param("name", truncate(visitor.name(), 160))
                .param("handle", visitor.handle())
                .param("body", text)
                .update();
    }

    @Transactional
    public void edit(String slug, long id, String body, Authentication authentication) {
        Visitor visitor = requireVisitor(authentication);
        StoredComment comment = lockComment(slug, id);
        if (!comment.authorKey().equals(visitor.key())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        jdbc.sql("UPDATE portfolio_comment SET body = :body, edited_at = CURRENT_TIMESTAMP WHERE id = :id")
                .param("body", validateBody(body))
                .param("id", id)
                .update();
    }

    @Transactional
    public void delete(String slug, long id, Authentication authentication) {
        Visitor visitor = requireVisitor(authentication);
        StoredComment comment = lockComment(slug, id);
        if (!comment.authorKey().equals(visitor.key()) && !visitor.admin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        jdbc.sql("""
                UPDATE portfolio_comment
                SET body = '', deleted_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """).param("id", id).update();
        jdbc.sql("DELETE FROM portfolio_comment_reaction WHERE comment_id = :id").param("id", id).update();
    }

    @Transactional
    public void react(String slug, long id, int reaction, Authentication authentication) {
        Visitor visitor = requireVisitor(authentication);
        if (reaction != 1 && reaction != -1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a like or dislike.");
        }
        lockComment(slug, id);
        int previous = jdbc.sql("""
                SELECT reaction FROM portfolio_comment_reaction WHERE comment_id = :id AND actor_key = :actor
                """).param("id", id).param("actor", visitor.key()).query(Integer.class).optional().orElse(0);

        if (previous == reaction) {
            jdbc.sql("DELETE FROM portfolio_comment_reaction WHERE comment_id = :id AND actor_key = :actor")
                    .param("id", id).param("actor", visitor.key()).update();
        } else if (previous == 0) {
            jdbc.sql("""
                    INSERT INTO portfolio_comment_reaction (comment_id, actor_key, reaction)
                    VALUES (:id, :actor, :reaction)
                    """).param("id", id).param("actor", visitor.key()).param("reaction", reaction).update();
        } else {
            jdbc.sql("""
                    UPDATE portfolio_comment_reaction SET reaction = :reaction
                    WHERE comment_id = :id AND actor_key = :actor
                    """).param("id", id).param("actor", visitor.key()).param("reaction", reaction).update();
        }
    }

    static Visitor requireVisitor(Authentication authentication) {
        Visitor visitor = Visitor.from(authentication);
        if (visitor == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return visitor;
    }

    private static Comment readComment(ResultSet rs, Visitor visitor) throws SQLException {
        var createdAt = rs.getObject("created_at", OffsetDateTime.class);
        boolean deleted = rs.getObject("deleted_at") != null;
        boolean owned = !deleted && visitor != null && Objects.equals(rs.getString("author_key"), visitor.key());
        String body = rs.getString("body");
        return new Comment(
                rs.getLong("id"),
                rs.getObject("parent_id", Long.class),
                deleted ? "" : rs.getString("author_name"),
                deleted ? "" : rs.getString("author_handle"),
                body,
                deleted ? "" : renderMarkdown(body),
                createdAt.toString(),
                createdAt.withOffsetSameInstant(ZoneOffset.UTC).format(DISPLAY_DATE),
                rs.getObject("edited_at") != null,
                deleted,
                owned,
                !deleted && (owned || visitor != null && visitor.admin()),
                rs.getLong("likes"),
                rs.getLong("dislikes"),
                rs.getInt("viewer_reaction"));
    }

    private static String renderMarkdown(String body) {
        var document = MARKDOWN.parse(body);
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Image image) {
                if (image.getFirstChild() instanceof Text alt) {
                    image.insertBefore(new Text(alt.getLiteral()));
                }
                image.unlink();
            }
        });
        return COMMENT_HTML.render(document);
    }

    private StoredComment lockComment(String slug, long id) {
        return jdbc.sql("""
                SELECT author_key, parent_id
                FROM portfolio_comment
                WHERE post_slug = :slug AND id = :id AND deleted_at IS NULL
                FOR UPDATE
                """)
                .param("slug", slug)
                .param("id", id)
                .query((rs, rowNum) -> new StoredComment(rs.getString("author_key"), rs.getObject("parent_id", Long.class)))
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found."));
    }

    private static String validateBody(String value) {
        String body = value.strip();
        if (body.isEmpty() || body.length() > MAX_BODY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 1–4,000 characters for your comment.");
        }
        return body;
    }

    private static String truncate(String text, int limit) {
        return text.substring(0, text.offsetByCodePoints(0, Math.min(text.codePointCount(0, text.length()), limit)));
    }

    private record StoredComment(String authorKey, Long parentId) {}

    public record Discussion(List<Thread> threads, List<String> mentions, int count, String order) {}

    public record Thread(Comment comment, List<Comment> replies) {}

    public record Comment(
            long id, Long parentId, String author, String handle, String body, String html,
            String isoDate, String displayDate, boolean edited, boolean deleted,
            boolean canEdit, boolean canDelete, long likes, long dislikes, int viewerReaction) {}
}
