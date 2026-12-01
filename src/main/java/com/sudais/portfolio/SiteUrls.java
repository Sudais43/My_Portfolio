package com.sudais.portfolio;

import com.sudais.portfolio.content.ContentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Objects;
import java.util.stream.Stream;

@RestController
class SiteUrls {
    private final String base;
    private final ContentService content;

    SiteUrls(@Value("${portfolio.base-url}") String base, ContentService content, Environment environment) {
        URI url = URI.create(base);
        String scheme = url.getScheme();
        boolean https = "https".equals(scheme);
        if (!(https || ("http".equals(scheme) && !environment.matchesProfiles("prod")))
                || url.getHost() == null || url.getRawUserInfo() != null
                || url.getRawQuery() != null || url.getRawFragment() != null
                || !Objects.equals(url.getPath(), "") && !Objects.equals(url.getPath(), "/")) {
            throw new IllegalArgumentException("PORTFOLIO_BASE_URL must be a site origin, with HTTPS in production");
        }
        this.base = scheme + "://" + url.getRawAuthority();
        this.content = content;
    }

    String base() {
        return base;
    }

    @GetMapping(value = "/robots.txt", produces = "text/plain")
    String robots() {
        return "User-agent: *\nDisallow: /login\nSitemap: " + base + "/sitemap.xml\n";
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml")
    String sitemap() {
        var pages = Stream.of("/", "/about", "/projects", "/blog")
                .map(path -> "  <url><loc>" + base + path + "</loc></url>\n");
        var entries = Stream.concat(content.projects().stream(), content.posts().stream())
                .map(entry -> "  <url><loc>" + base + entry.url() + "</loc></url>\n");
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                + String.join("", Stream.concat(pages, entries).toList()) + "</urlset>\n";
    }
}
