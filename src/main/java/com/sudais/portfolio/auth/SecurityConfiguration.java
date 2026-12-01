package com.sudais.portfolio.auth;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;

@Configuration
class SecurityConfiguration {
    @Bean
    SecurityFilterChain portfolioSecurity(HttpSecurity http, LoginOptions options) throws Exception {
        http.authorizeHttpRequests(access -> access
                    .requestMatchers("/error").permitAll()
                    .requestMatchers(HttpMethod.POST, "/login").permitAll()
                    .requestMatchers(HttpMethod.POST, "/contact", "/blog/*/comments", "/blog/*/comments/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/**").permitAll()
                    .requestMatchers(HttpMethod.HEAD, "/**").permitAll()
                    .anyRequest().denyAll())
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint((request, response, exception) -> {
                    String path = request.getServletPath();
                    int comments = path.indexOf("/comments");
                    String destination = comments > 0 ? path.substring(0, comments) + "#comments" : "/#contact";
                    response.sendRedirect("/login?returnTo=" + encode(LoginDestination.sanitize(destination)));
                }))
                .logout(logout -> logout.logoutSuccessUrl("/"));

        if (!options.registrations().isEmpty()) {
            var clients = new InMemoryClientRegistrationRepository(options.registrations());
            http.oauth2Login(login -> login
                    .clientRegistrationRepository(clients)
                    .loginPage("/login")
                    .successHandler((request, response, auth) -> response.sendRedirect(LoginDestination.take(request)))
                    .failureHandler((request, response, failure) -> response.sendRedirect("/login?error&returnTo="
                            + encode(LoginDestination.take(request)))));
        }

        if (options.localLogin()) {
            var encoder = new BCryptPasswordEncoder();
            var user = User.withUsername("portfolio-test")
                    .password(encoder.encode(options.localPassword()))
                    .roles("USER")
                    .build();
            var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(user));
            provider.setPasswordEncoder(encoder);
            http.authenticationProvider(provider).formLogin(login -> login
                    .loginPage("/login")
                    .successHandler((request, response, auth) ->
                            response.sendRedirect(LoginDestination.sanitize(request.getParameter("returnTo"))))
                    .failureHandler((request, response, failure) -> response.sendRedirect("/login?error&returnTo="
                            + encode(LoginDestination.sanitize(request.getParameter("returnTo"))))));
        }
        return http.build();
    }

    private static String encode(String input) {
        return URLEncoder.encode(input, StandardCharsets.UTF_8);
    }
}
