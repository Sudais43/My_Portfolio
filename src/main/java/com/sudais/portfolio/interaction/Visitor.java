package com.sudais.portfolio.interaction;

import java.text.Normalizer;
import java.util.Locale;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

record Visitor(String key, String name, String handle, String email, boolean admin) {
    static Visitor from(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }

        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        if (authentication instanceof OAuth2AuthenticationToken oauth) {
            var user = oauth.getPrincipal();
            var provider = oauth.getAuthorizedClientRegistrationId();
            String displayName = firstPresent(user.getAttribute("name"), user.getAttribute("login"), "Visitor");
            String handle = handle(firstPresent(user.getAttribute("login"), displayName));
            return new Visitor(provider + ":" + oauth.getName(), displayName, handle,
                    firstPresent(user.<String>getAttribute("email")), admin);
        }

        String username = authentication.getName();
        return new Visitor("local:" + username, username, handle(username), "", admin);
    }

    private static String firstPresent(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return "";
    }

    private static String handle(String name) {
        String candidate = Normalizer.normalize(name, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_-]+", "-")
                .replaceAll("^-+|-+$", "");
        if (candidate.isEmpty()) {
            return "visitor";
        }
        return candidate.substring(0, Math.min(candidate.length(), 64));
    }
}
