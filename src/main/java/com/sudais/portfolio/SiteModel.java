package com.sudais.portfolio;

import com.sudais.portfolio.auth.LoginOptions;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.servlet.error.BasicErrorController;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.Year;

@ControllerAdvice(assignableTypes = {SiteController.class, BasicErrorController.class})
class SiteModel {
    private final SiteProfile profile;
    private final SiteUrls urls;
    private final LoginOptions login;
    private final boolean showcase;

    SiteModel(SiteProfile profile, SiteUrls urls, LoginOptions login,
              @Value("${portfolio.showcase:false}") boolean showcase) {
        this.profile = profile;
        this.urls = urls;
        this.login = login;
        this.showcase = showcase;
    }

    @ModelAttribute
    void common(HttpServletRequest request, Model model) {
        String path = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String originalPath
                ? originalPath : request.getRequestURI();
        model.addAttribute("profile", profile);
        model.addAttribute("siteTitle", profile.name());
        model.addAttribute("siteDescription", profile.description());
        model.addAttribute("pageTitle", profile.name());
        model.addAttribute("pageDescription", profile.description());
        model.addAttribute("currentYear", Year.now().getValue());
        model.addAttribute("siteUrl", urls.base());
        model.addAttribute("currentPath", path);
        model.addAttribute("canonicalUrl", urls.base() + path);
        model.addAttribute("ogImage", urls.base() + "/og");
        model.addAttribute("oauthProviders", login.providers());
        model.addAttribute("localLogin", login.localLogin());
        model.addAttribute("showcase", showcase);
    }
}
