package backend.newsletter;

import backend.service.EmailSender;
import backend.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the double opt-in newsletter. Emails are captured instead of sent. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class NewsletterApiTest {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private EmailSender emailSender;

    private static String address() {
        return "news-" + UUID.randomUUID() + "@example.com";
    }

    private void subscribe(String email) throws Exception {
        mvc.perform(post("/api/v1/newsletter/subscribers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());
    }

    /** @return the token from the link in the email sent to {@code email} with a subject containing {@code subject} */
    private String tokenFromEmail(String email, String subject) {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(email), contains(subject), body.capture());
        Matcher m = TOKEN.matcher(body.getValue());
        assertThat(m.find()).as("email contains a token link").isTrue();
        return m.group(1);
    }

    private void postToken(String path, String token, int expectedStatus) throws Exception {
        mvc.perform(post("/api/v1/newsletter/" + path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\"}"))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void fullDoubleOptInFlow() throws Exception {
        String email = address();
        subscribe(email);

        String confirmToken = tokenFromEmail(email, "Confirm");
        postToken("confirm", confirmToken, 204);
        postToken("confirm", confirmToken, 400); // single use

        String unsubscribeToken = tokenFromEmail(email, "Welcome");
        postToken("unsubscribe", unsubscribeToken, 204);
        postToken("unsubscribe", unsubscribeToken, 204); // idempotent

        ApiClient api = new ApiClient(mvc);
        mvc.perform(get("/api/v1/admin/newsletter/subscribers?status=UNSUBSCRIBED&size=100")
                        .header("Authorization", api.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].email", hasItem(email)))
                .andExpect(jsonPath("$.items[0].confirmTokenHash").doesNotExist());
    }

    @Test
    void anAlreadyConfirmedAddressGetsNoSecondEmailButTheSameAnswer() throws Exception {
        String email = address();
        subscribe(email);
        postToken("confirm", tokenFromEmail(email, "Confirm"), 204);

        subscribe(email); // looks identical to the caller (202 + same message)

        // Exactly one confirmation email and one welcome email in total.
        verify(emailSender).send(eq(email), contains("Confirm"), anyString());
        verify(emailSender).send(eq(email), contains("Welcome"), anyString());
    }

    @Test
    void invalidInputAndTokensAreRejected() throws Exception {
        mvc.perform(post("/api/v1/newsletter/subscribers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        postToken("confirm", "garbage-token", 400);
        postToken("unsubscribe", "garbage-token", 400);
        verify(emailSender, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void subscriberListIsForAdminsOnly() throws Exception {
        ApiClient api = new ApiClient(mvc);
        mvc.perform(get("/api/v1/admin/newsletter/subscribers").header("Authorization", api.newCustomer().bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/newsletter/subscribers")).andExpect(status().isUnauthorized());
    }
}
