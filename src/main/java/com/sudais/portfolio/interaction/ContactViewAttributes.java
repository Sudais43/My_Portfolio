package com.sudais.portfolio.interaction;

import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
class ContactViewAttributes {
    private final ContactService contact;

    ContactViewAttributes(ContactService contact) {
        this.contact = contact;
    }

    @ModelAttribute
    void populate(Model model, Authentication authentication) {
        Visitor visitor = Visitor.from(authentication);
        model.addAttribute("visitorSignedIn", visitor != null);
        model.addAttribute("contactReady", contact.ready());
        model.addAttribute("turnstileSiteKey", contact.siteKey());
        if (!model.containsAttribute("contactValues")) {
            model.addAttribute("contactValues", visitor == null
                    ? new ContactForm("", "", "", "", "")
                    : new ContactForm(visitor.name(), visitor.email(), "", "", "").forRetry());
        }
    }
}
