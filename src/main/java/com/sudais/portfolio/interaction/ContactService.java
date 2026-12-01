package com.sudais.portfolio.interaction;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
class ContactService {
    private static final Logger LOG = LoggerFactory.getLogger(ContactService.class);
    private static final String TURNSTILE_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final String RESEND_URL = "https://api.resend.com/emails";

    private final RestClient http;
    private final boolean local;
    private final String siteKey;
    private final String secretKey;
    private final String hostname;
    private final String resendKey;
    private final String emailFrom;
    private final String emailTo;

    ContactService(RestClient.Builder client, Environment environment,
            @Value("${TURNSTILE_SITE_KEY:${NEXT_PUBLIC_TURNSTILE_SITE_KEY:}}") String siteKey,
            @Value("${TURNSTILE_SECRET_KEY:}") String secretKey,
            @Value("${TURNSTILE_HOSTNAME:}") String hostname,
            @Value("${RESEND_API_KEY:}") String resendKey,
            @Value("${EMAIL_FROM:}") String emailFrom,
            @Value("${EMAIL_TO:}") String emailTo) {
        this.http = client.build();
        this.local = environment.matchesProfiles("local & !prod");
        this.siteKey = siteKey.strip();
        this.secretKey = secretKey.strip();
        this.hostname = hostname.strip();
        this.resendKey = resendKey.strip();
        this.emailFrom = emailFrom.strip();
        this.emailTo = emailTo.strip();
    }

    boolean ready() {
        return local || !siteKey.isBlank() && !secretKey.isBlank() && !resendKey.isBlank()
                && !emailFrom.isBlank() && !emailTo.isBlank();
    }

    String siteKey() {
        return local ? "" : siteKey;
    }

    Outcome send(ContactForm form) {
        if (!ready()) {
            return Outcome.UNAVAILABLE;
        }
        if (local) {
            return Outcome.PREVIEW;
        }

        String token = form.token();
        if (token.isBlank()) {
            return Outcome.CHALLENGE_FAILED;
        }
        try {
            if (!verify(token)) {
                return Outcome.CHALLENGE_FAILED;
            }

            String safeName = form.name().replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]+", " ");
            var request = Map.of(
                    "from", emailFrom,
                    "to", List.of(emailTo),
                    "reply_to", form.email(),
                    "subject", "Message from " + safeName + " on Portfolio",
                    "text", "From: " + safeName + " (" + form.email() + ")\n\n" + form.message());
            var receipt = http.post().uri(RESEND_URL)
                    .headers(headers -> headers.setBearerAuth(resendKey))
                    .header("Idempotency-Key", "portfolio-contact/" + hashToken(token))
                    .contentType(MediaType.APPLICATION_JSON).body(request)
                    .retrieve().body(Receipt.class);
            return receipt != null && receipt.id() != null && !receipt.id().isBlank()
                    ? Outcome.SENT : Outcome.UNAVAILABLE;
        } catch (RestClientException exception) {
            LOG.warn("Portfolio contact provider call failed with {}", exception.getClass().getSimpleName());
            return Outcome.UNAVAILABLE;
        }
    }

    private boolean verify(String token) {
        var body = new LinkedMultiValueMap<String, String>();
        body.add("secret", secretKey);
        body.add("response", token);

        var result = http.post().uri(TURNSTILE_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body)
                .retrieve().body(Verification.class);
        return result != null && result.success() && "contact".equals(result.action())
                && (hostname.isBlank() || hostname.equalsIgnoreCase(result.hostname()));
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    enum Outcome { SENT, PREVIEW, CHALLENGE_FAILED, UNAVAILABLE }

    private record Verification(boolean success, String action, String hostname) {}

    private record Receipt(String id) {}
}
