package com.sudais.portfolio.interaction;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

record Visitor(String name, String email) {
    static Visitor from(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }

        if (authentication instanceof OAuth2AuthenticationToken oauth) {
            var user = oauth.getPrincipal();
            String displayName = firstPresent(user.getAttribute("name"), user.getAttribute("login"), "Visitor");
            return new Visitor(displayName, firstPresent(user.<String>getAttribute("email")));
        }

        return new Visitor(authentication.getName(), "");
    }

    private static String firstPresent(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return "";
    }
}
