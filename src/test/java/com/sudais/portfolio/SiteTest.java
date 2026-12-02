package com.sudais.portfolio;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "portfolio.auth.local-password=site-test-password",
        "portfolio.auth.google-id=stub-google-client",
        "portfolio.auth.google-secret=stub-google-secret",
        "portfolio.auth.github-id=stub-github-client",
        "portfolio.auth.github-secret=stub-github-secret"
})
@ActiveProfiles("local")
@AutoConfigureMockMvc
class SiteTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void portfolioAndAssetsArePublic() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Muhammad Sudais")))
                .andExpect(content().string(containsString("src=\"/images/projects/eco_marketplace/card.jpg\"")));
        mvc.perform(get("/about")).andExpect(status().isOk());
        mvc.perform(get("/projects")).andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"/images/projects/eco_marketplace/card.jpg\"")))
                .andExpect(content().string(containsString("src=\"/images/projects/fitness_tracker/card.jpg\"")));
        mvc.perform(get("/projects/eco_marketplace")).andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"/images/projects/eco_marketplace/cover.jpg\"")));
        mvc.perform(get("/images/projects/eco_marketplace/card.jpg")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));
        mvc.perform(get("/images/projects/eco_marketplace/cover.jpg")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));
        mvc.perform(get("/projects/fitness_tracker")).andExpect(status().isOk())
                .andExpect(content().string(containsString("RELIV")))
                .andExpect(content().string(containsString("src=\"/images/projects/fitness_tracker/cover.jpg\"")));
        mvc.perform(get("/blog")).andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"/images/blog/hello-world/cover.jpg\"")));
        mvc.perform(get("/blog/hello-world")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"comments\""))));
        mvc.perform(get("/projects/not-a-project")).andExpect(status().isNotFound());
        mvc.perform(get("/resume.pdf")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mvc.perform(get("/sitemap.xml")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/blog/hello-world")));
        mvc.perform(get("/og")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void configuredProvidersStartOAuthAuthorization() throws Exception {
        mvc.perform(get("/login").param("returnTo", "/about#contact"))
                .andExpect(content().string(containsString("Continue with Google")))
                .andExpect(content().string(containsString("Continue with GitHub")));
        mvc.perform(get("/login/google").param("returnTo", "/about#contact"))
                .andExpect(redirectedUrl("/oauth2/authorization/google"));
        mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(header().string("Location", startsWith("https://accounts.google.com/")));
        mvc.perform(get("/oauth2/authorization/github"))
                .andExpect(header().string("Location", startsWith("https://github.com/login/oauth/authorize")));
    }

    @Test
    void localLoginRestoresTheDestinationAndBlocksExternalRedirects() throws Exception {
        var session = (MockHttpSession) mvc.perform(post("/login").with(csrf())
                        .param("username", "portfolio-test").param("password", "site-test-password")
                        .param("returnTo", "/about#contact"))
                .andExpect(redirectedUrl("/about#contact"))
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/about").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign out")));
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/login").with(csrf())
                        .param("username", "portfolio-test").param("password", "site-test-password")
                        .param("returnTo", "//example.com"))
                .andExpect(redirectedUrl("/"));
    }
}
