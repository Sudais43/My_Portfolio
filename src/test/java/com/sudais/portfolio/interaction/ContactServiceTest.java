package com.sudais.portfolio.interaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ContactServiceTest {
    private static final String VERIFY = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final String SEND = "https://api.resend.com/emails";
    private static final ContactForm MESSAGE =
            new ContactForm("Test Visitor", "visitor@example.test", "Example message", "challenge", "/#contact");

    private MockRestServiceServer server;
    private ContactService service;

    @BeforeEach
    void useMockProviders() {
        var client = RestClient.builder();
        server = MockRestServiceServer.bindTo(client).build();
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        service = new ContactService(client, env, "site-test", "secret-test", "portfolio.example",
                "re_test", "portfolio@example.test", "owner@example.test");
    }

    @Test
    void verifiesChallengeBeforeSendingReplyableEmail() {
        server.expect(requestTo(VERIFY))
                .andExpect(method(POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(allOf(containsString("secret=secret-test"), containsString("response=challenge"))))
                .andRespond(withSuccess(
                        """
                        {"success":true,"action":"contact","hostname":"portfolio.example","error-codes":[]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(SEND))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Bearer re_test"))
                .andExpect(header("Idempotency-Key", startsWith("portfolio-contact/")))
                .andExpect(jsonPath("$.from").value("portfolio@example.test"))
                .andExpect(jsonPath("$.to[0]").value("owner@example.test"))
                .andExpect(jsonPath("$.reply_to").value("visitor@example.test"))
                .andExpect(jsonPath("$.text").value(containsString("Example message")))
                .andRespond(withSuccess("{\"id\":\"test-delivery\"}", MediaType.APPLICATION_JSON));

        assertThat(service.send(MESSAGE)).isEqualTo(ContactService.Outcome.SENT);
        server.verify();
    }

    @Test
    void rejectsChallengesFromAnotherActionOrHostname() {
        server.expect(requestTo(VERIFY))
                .andRespond(withSuccess(
                        """
                        {"success":true,"action":"other","hostname":"portfolio.example"}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(VERIFY))
                .andRespond(withSuccess(
                        """
                        {"success":true,"action":"contact","hostname":"other.example"}
                        """, MediaType.APPLICATION_JSON));

        assertThat(service.send(MESSAGE)).isEqualTo(ContactService.Outcome.CHALLENGE_FAILED);
        assertThat(service.send(MESSAGE)).isEqualTo(ContactService.Outcome.CHALLENGE_FAILED);
        server.verify();
    }
}
