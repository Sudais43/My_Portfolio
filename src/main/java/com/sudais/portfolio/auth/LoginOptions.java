package com.sudais.portfolio.auth;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class LoginOptions {
    private final List<ClientRegistration> registrations;
    private final String localPassword;

    public LoginOptions(Options options, Environment environment) {
        this.registrations = Stream.of(
                registration(CommonOAuth2Provider.GOOGLE, "google", options.googleId(), options.googleSecret()),
                registration(CommonOAuth2Provider.GITHUB, "github", options.githubId(), options.githubSecret())
        ).filter(Objects::nonNull).toList();
        this.localPassword = environment.matchesProfiles("local & !prod") && StringUtils.hasText(options.localPassword())
                ? options.localPassword() : null;
    }

    private static ClientRegistration registration(CommonOAuth2Provider provider, String id, String clientId, String secret) {
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(secret)) {
            return null;
        }
        return provider.getBuilder(id).clientId(clientId).clientSecret(secret).build();
    }

    List<ClientRegistration> registrations() {
        return registrations;
    }

    String localPassword() {
        return localPassword;
    }

    public boolean localLogin() {
        return localPassword != null;
    }

    public List<Provider> providers() {
        return registrations.stream()
                .map(r -> new Provider(r.getRegistrationId(), r.getClientName(), "/login/" + r.getRegistrationId()))
                .toList();
    }

    public record Provider(String id, String name, String url) {}

    @ConfigurationProperties("portfolio.auth")
    public record Options(String googleId, String googleSecret, String githubId, String githubSecret, String localPassword) {}
}
