package com.sudais.portfolio.interaction;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.BindParam;

public record ContactForm(
        @NotBlank(message = "Enter your name.")
        @Size(min = 2, max = 30, message = "Use 2–30 characters for your name.") String name,
        @NotBlank(message = "Enter a reply email.")
        @Email(message = "Enter a valid reply email.")
        @Size(max = 254, message = "Use at most 254 characters for your email.") String email,
        @NotBlank(message = "Enter a message.")
        @Size(min = 4, max = 380, message = "Use 4–380 characters for your message.") String message,
        @BindParam("cf-turnstile-response") @Size(max = 2048, message = "Please complete the security check again.")
        String token,
        String returnTo) {

    public ContactForm {
        name = normalize(name);
        email = normalize(email);
        message = normalize(message);
        token = normalize(token);
        returnTo = "/about#contact".equals(returnTo) ? "/about#contact" : "/#contact";
    }

    ContactForm forRetry() {
        return new ContactForm(limit(name, 30), limit(email, 254), limit(message, 380), "", returnTo);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip();
    }

    private static String limit(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        int end = Character.isHighSurrogate(value.charAt(maxLength - 1)) ? maxLength - 1 : maxLength;
        return value.substring(0, end);
    }
}
