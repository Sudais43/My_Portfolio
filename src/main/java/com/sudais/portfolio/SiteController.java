package com.sudais.portfolio;

import com.sudais.portfolio.auth.LoginDestination;
import com.sudais.portfolio.auth.LoginOptions;
import com.sudais.portfolio.content.ContentEntry;
import com.sudais.portfolio.content.ContentService;
import com.sudais.portfolio.interaction.CommentService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Controller
class SiteController {
    private final ContentService content;
    private final CommentService comments;
    private final LoginOptions login;
    private final SiteProfile profile;
    private final SiteUrls urls;
    private final ObjectMapper json;

    SiteController(ContentService content, CommentService comments, LoginOptions login,
                   SiteProfile profile, SiteUrls urls, ObjectMapper json) {
        this.content = content;
        this.comments = comments;
        this.login = login;
        this.profile = profile;
        this.urls = urls;
        this.json = json;
    }

    @GetMapping("/")
    String home(Model model) {
        model.addAttribute("projects", content.projects());
        return "home";
    }

    @GetMapping("/about")
    String about(Model model) {
        describe(model, "About", "Learn about Muhammad Sudais, his experience, and his development skills.");
        return "about";
    }

    @GetMapping("/projects")
    String projects(@RequestParam(defaultValue = "") String q, Model model) {
        describe(model, "Projects", "Here are some projects I have worked on.");
        model.addAttribute("query", q.strip());
        model.addAttribute("projects", content.projects(q));
        structuredData(model, Map.of(
                "@context", "https://schema.org",
                "@type", "CollectionPage",
                "name", "Projects",
                "url", urls.base() + "/projects",
                "hasPart", content.projects().stream().map(entry -> Map.of(
                        "@type", "SoftwareApplication",
                        "name", entry.title(),
                        "description", entry.description(),
                        "url", urls.base() + entry.url())).toList()
        ));
        return "projects";
    }

    @GetMapping("/projects/{slug}")
    String project(@PathVariable String slug, Model model) {
        describeEntry(model, content.project(slug).orElseThrow(SiteController::missing));
        return "project";
    }

    @GetMapping("/blog")
    String blog(@RequestParam(defaultValue = "") String q, Model model) {
        describe(model, "Blog", "My thoughts on technology.");
        model.addAttribute("query", q.strip());
        model.addAttribute("posts", content.posts(q));
        structuredData(model, Map.of(
                "@context", "https://schema.org",
                "@type", "Blog",
                "name", "Blog",
                "url", urls.base() + "/blog",
                "author", Map.of("@type", "Person", "name", profile.name(), "url", urls.base(),
                        "sameAs", profile.socials().stream().map(SiteProfile.Social::href).toList())
        ));
        return "blog";
    }

    @GetMapping("/blog/{slug}")
    String post(@PathVariable String slug, @RequestParam(required = false) String commentOrder,
                Authentication authentication, Model model) {
        describeEntry(model, content.post(slug).orElseThrow(SiteController::missing));
        model.addAttribute("discussion", comments.view(slug, authentication, commentOrder));
        return "post";
    }

    @GetMapping("/login")
    String login(@RequestParam(required = false) String returnTo, HttpServletRequest request, Model model) {
        describe(model, "Sign in", "Sign in to comment or send a message.");
        model.addAttribute("returnTo", returnTo == null ? LoginDestination.read(request) : LoginDestination.sanitize(returnTo));
        model.addAttribute("loginError", request.getParameterMap().containsKey("error"));
        return "login";
    }

    @GetMapping("/login/{provider}")
    String startLogin(@PathVariable String provider, @RequestParam(defaultValue = "/") String returnTo,
                      HttpServletRequest request) {
        boolean enabled = login.providers().stream().anyMatch(option -> option.id().equals(provider));
        if (!enabled) {
            throw missing();
        }
        LoginDestination.remember(request, returnTo);
        return "redirect:/oauth2/authorization/" + provider;
    }

    private static void describeEntry(Model model, ContentEntry entry) {
        describe(model, entry.title(), entry.description());
        model.addAttribute("entry", entry);
        model.addAttribute("ogImage", model.getAttribute("siteUrl") + entry.coverUrl());
    }

    private static void describe(Model model, String title, String description) {
        model.addAttribute("pageTitle", title);
        model.addAttribute("pageDescription", description);
    }

    private void structuredData(Model model, Map<String, ?> values) {
        try {
            model.addAttribute("structuredData", json.writeValueAsString(values).replace("<", "\\u003c"));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not encode page metadata", exception);
        }
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
