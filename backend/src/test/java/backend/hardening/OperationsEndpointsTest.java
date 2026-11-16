package backend.hardening;

import backend.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Base64;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of what is exposed for operations: health, metrics (Basic auth), info (admin) and request limits. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class OperationsEndpointsTest {

    @Autowired
    private MockMvc mvc;

    private static String basic(String user, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void metricsNeedTheScraperCredentialsAndIncludeBusinessCounters() throws Exception {
        new ApiClient(mvc).admin(); // a login, so a business counter exists

        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").header("Authorization", basic("metrics", "wrong")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").header("Authorization", basic("metrics", "dev-only-metrics-password")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("shopkart_logins_total")))
                .andExpect(content().string(containsString("jvm_")));
        // A user's JWT is not a metrics credential.
        mvc.perform(get("/actuator/prometheus").header("Authorization", new ApiClient(mvc).newCustomer().bearer()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otherActuatorEndpointsAreForAdministratorsOnly() throws Exception {
        ApiClient api = new ApiClient(mvc);

        mvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/info").header("Authorization", api.newCustomer().bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/info").header("Authorization", api.admin())).andExpect(status().isOk());
        mvc.perform(get("/actuator/env").header("Authorization", api.admin())).andExpect(status().isNotFound());
    }

    @Test
    void oversizedRequestsAreRejectedBeforeParsing() throws Exception {
        String huge = "{\"email\":\"" + "x".repeat(1_100_000) + "\"}";

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(huge))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.traceId").exists());
    }
}
