package com.sudais.portfolio.interaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:interaction-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "portfolio.auth.local-password=interaction-test-password"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class InteractionTest {
    private static final String POST_URL = "/blog/hello-world";
    private static final String COMMENTS = POST_URL + "/comments";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void clearComments() {
        jdbc.sql("DELETE FROM portfolio_comment_reaction").update();
        jdbc.sql("DELETE FROM portfolio_comment WHERE parent_id IS NOT NULL").update();
        jdbc.sql("DELETE FROM portfolio_comment").update();
    }

    @Test
    void commentsArePublicAndMutationsRequireLoginAndCsrf() throws Exception {
        mvc.perform(get(POST_URL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No comments yet.")));

        mvc.perform(post(COMMENTS).with(csrf()).param("body", "Anonymous comment"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post(COMMENTS).with(user("writer")).param("body", "Missing CSRF"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/blog/missing/comments").with(user("writer")).with(csrf()).param("body", "Missing post"))
                .andExpect(status().isNotFound());
    }

    @Test
    void commentsCanBeEditedRepliedToReactedToAndDeleted() throws Exception {
        mvc.perform(post(COMMENTS).with(user("writer")).with(csrf()).param("body", "A first comment"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        long id = jdbc.sql("SELECT id FROM portfolio_comment").query(Long.class).single();
        String commentUrl = COMMENTS + "/" + id;

        mvc.perform(post(commentUrl + "/edit").with(user("reader")).with(csrf()).param("body", "Unauthorized edit"))
                .andExpect(status().isForbidden());
        mvc.perform(post(commentUrl + "/delete").with(user("reader")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post(commentUrl + "/edit").with(user("writer")).with(csrf())
                        .param("body", "**Updated comment** <script>alert(1)</script>"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(post(COMMENTS).with(user("reader")).with(csrf())
                        .param("parentId", Long.toString(id)).param("body", "A public reply"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(post(commentUrl + "/reaction").with(user("reader")).with(csrf()).param("reaction", "1"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(get(POST_URL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>Updated comment</strong>")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
                .andExpect(content().string(containsString("A public reply")))
                .andExpect(content().string(containsString("1 likes")));

        mvc.perform(post(commentUrl + "/reaction").with(user("reader")).with(csrf()).param("reaction", "-1"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(get(POST_URL).with(user("reader")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-pressed=\"true\"")));
        mvc.perform(post(commentUrl + "/reaction").with(user("reader")).with(csrf()).param("reaction", "-1"))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(get(POST_URL))
                .andExpect(content().string(containsString("0 dislikes")));

        mvc.perform(post(commentUrl + "/delete").with(user("writer")).with(csrf()))
                .andExpect(redirectedUrl(POST_URL + "#comments"));
        mvc.perform(get(POST_URL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This comment was deleted.")))
                .andExpect(content().string(not(containsString("Updated comment"))))
                .andExpect(content().string(containsString("A public reply")));
    }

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
