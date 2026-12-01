package com.sudais.portfolio.interaction;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class ContactController {
    private final ContactService contact;

    ContactController(ContactService contact) {
        this.contact = contact;
    }

    @PostMapping("/contact")
    String submit(@Valid @ModelAttribute("contactInput") ContactForm form, BindingResult errors,
            Authentication authentication, RedirectAttributes redirect) {
        CommentService.requireVisitor(authentication);
        if (errors.hasErrors()) {
            redirect.addFlashAttribute("contactErrors", errors.getAllErrors().stream()
                    .map(DefaultMessageSourceResolvable::getDefaultMessage).distinct().toList());
            redirect.addFlashAttribute("contactValues", form.forRetry());
            return "redirect:" + form.returnTo();
        }

        switch (contact.send(form)) {
            case SENT -> redirect.addFlashAttribute("contactNotice", "Thank you. Your message was sent.");
            case PREVIEW -> redirect.addFlashAttribute("contactNotice", "Test message accepted. Local preview does not send email.");
            case CHALLENGE_FAILED -> retry(redirect, form, "Please complete the security check again.");
            case UNAVAILABLE -> retry(redirect, form, "The contact form is temporarily unavailable. You can send an email directly.");
        }
        return "redirect:" + form.returnTo();
    }

    private static void retry(RedirectAttributes redirect, ContactForm form, String error) {
        redirect.addFlashAttribute("contactErrors", List.of(error));
        redirect.addFlashAttribute("contactValues", form.forRetry());
    }
}
