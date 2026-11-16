package backend.account;

import backend.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the password change and its effect on sessions. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class AccountApiTest {

    private static final String NEW_PASSWORD = "An0therStr0ngPass!";

    @Autowired
    private MockMvc mvc;

    private static String body(String current, String next) {
        return "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
    }

    @Test
    void passwordChangeRequiresLogin() throws Exception {
        mvc.perform(post("/api/v1/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content(body(ApiClient.PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidChangesAreRejectedWithoutEchoingPasswords() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String token = api.newCustomer().bearer();

        mvc.perform(post("/api/v1/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body("Wrong-current-123", NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The current password is incorrect."));

        mvc.perform(post("/api/v1/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(ApiClient.PASSWORD, ApiClient.PASSWORD)))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(ApiClient.PASSWORD, "weak1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(content().string(not(containsString("weak1"))));
    }

    @Test
    void changingThePasswordReplacesItAndEndsAllSessions() throws Exception {
        ApiClient api = new ApiClient(mvc);
        ApiClient.Customer customer = api.newCustomer();
        ApiClient.Session session = api.loginSession(customer.email(), ApiClient.PASSWORD);

        mvc.perform(post("/api/v1/users/me/password").header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body(ApiClient.PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isNoContent());

        // The access token used for the change (and every other old one) stops working immediately.
        mvc.perform(get("/api/v1/users/me").header("Authorization", session.bearer()))
                .andExpect(status().isUnauthorized());

        // The old password no longer works; the new one does.
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + customer.email() + "\",\"password\":\"" + ApiClient.PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        String fresh = api.login(customer.email(), NEW_PASSWORD);
        mvc.perform(get("/api/v1/users/me").header("Authorization", fresh)).andExpect(status().isOk());

        // Existing sessions cannot be renewed.
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + session.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }
}
