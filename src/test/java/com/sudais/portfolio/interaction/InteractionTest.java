package com.sudais.portfolio.interaction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "portfolio.auth.local-password=interaction-test-password")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class InteractionTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void contactRequiresAuthenticationAndValidatesBeforeAcceptingLocalPreview() throws Exception {
        mvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign in to send a message")))
                .andExpect(content().string(containsString("mailto:")))
                .andExpect(content().string(not(containsString("action=\"/contact\""))));

        mvc.perform(post("/contact").with(csrf()))
                .andExpect(status().is3xxRedirection());
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/login").with(csrf())
                        .param("username", "portfolio-test").param("password", "interaction-test-password")
                        .param("returnTo", "/about#contact"))
                .andExpect(redirectedUrl("/about#contact"))
                .andExpect(authenticated().withUsername("portfolio-test"))
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/about").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/contact\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(post("/contact").session(session).with(csrf())
                        .param("returnTo", "/about#contact").param("name", "A").param("email", "invalid")
                        .param("message", "Valid message"))
                .andExpect(redirectedUrl("/about#contact"))
                .andExpect(flash().attributeExists("contactErrors", "contactValues"));
        mvc.perform(post("/contact").session(session).with(csrf())
                        .param("returnTo", "//invalid.example").param("name", "Test Visitor")
                        .param("email", "visitor@example.test").param("message", "Test message from a signed-in user."))
                .andExpect(redirectedUrl("/#contact"))
                .andExpect(flash().attribute("contactNotice", "Test message accepted. Local preview does not send email."));
    }
}
