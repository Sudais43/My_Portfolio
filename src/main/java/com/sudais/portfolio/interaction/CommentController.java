package com.sudais.portfolio.interaction;

import com.sudais.portfolio.content.ContentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/blog/{slug}/comments")
class CommentController {
    private final ContentService content;
    private final CommentService comments;

    CommentController(ContentService content, CommentService comments) {
        this.content = content;
        this.comments = comments;
    }

    @PostMapping
    String post(@PathVariable String slug, @RequestParam(required = false) Long parentId,
            @RequestParam String body, Authentication authentication) {
        requirePost(slug);
        comments.post(slug, parentId, body, authentication);
        return redirect(slug);
    }

    @PostMapping("/{id}/edit")
    String edit(@PathVariable String slug, @PathVariable long id,
            @RequestParam String body, Authentication authentication) {
        requirePost(slug);
        comments.edit(slug, id, body, authentication);
        return redirect(slug);
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable String slug, @PathVariable long id, Authentication authentication) {
        requirePost(slug);
        comments.delete(slug, id, authentication);
        return redirect(slug);
    }

    @PostMapping("/{id}/reaction")
    String react(@PathVariable String slug, @PathVariable long id, @RequestParam int reaction,
            Authentication authentication) {
        requirePost(slug);
        comments.react(slug, id, reaction, authentication);
        return redirect(slug);
    }

    private void requirePost(String slug) {
        content.post(slug).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blog post not found."));
    }

    private static String redirect(String slug) {
        return "redirect:/blog/" + slug + "#comments";
    }
}
