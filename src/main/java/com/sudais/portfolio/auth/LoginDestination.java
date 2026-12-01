package com.sudais.portfolio.auth;

import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class LoginDestination {
    private static final String SESSION_KEY = LoginDestination.class.getName();
    private static final Pattern PUBLIC_PATH = Pattern.compile(
            "(?:/|/about|/(?:projects|blog)(?:/[a-z0-9_-]+)?)(?:#(?:contact|comments))?"
    );

    private LoginDestination() {}

    public static String sanitize(String destination) {
        return destination != null && PUBLIC_PATH.matcher(destination).matches() ? destination : "/";
    }

    public static void remember(HttpServletRequest request, String destination) {
        request.getSession().setAttribute(SESSION_KEY, sanitize(destination));
    }

    public static String read(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return sanitize(session == null ? null : (String) session.getAttribute(SESSION_KEY));
    }

    static String take(HttpServletRequest request) {
        String destination = read(request);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(SESSION_KEY);
        }
        return destination;
    }
}
