package backend.security;

import backend.config.DevDataSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end HTTP tests of the security layer: sign-up, sign-in, bearer-token access, role
 * checks, token rotation, uniform error bodies. Rate limiting is raised so these tests do not trip it.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "Str0ngPassw0rd!";

    @Autowired
    private MockMvc mvc;

    private static String json(String... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < kv.length; i += 2) {
            sb.append(i > 0 ? "," : "").append('"').append(kv[i]).append("\":\"").append(kv[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }

    private MvcResult postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private String registerNewUser() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", PASSWORD, "fullName", "Test User")))
                .andExpect(status().isCreated());
        return email;
    }

    private String loginBody(String email, String password) {
        return json("email", email, "password", password);
    }

    private String field(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    @Test
    void registerLoginAndCallProtectedEndpoint() throws Exception {
        String email = registerNewUser();

        MvcResult login = postJson("/api/v1/auth/login", loginBody(email, PASSWORD));
        org.assertj.core.api.Assertions.assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String accessToken = field(login, "$.accessToken");

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("bcrypt"))));
    }

    @Test
    void registrationResponseNeverContainsThePassword() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", PASSWORD, "fullName", "Test User")))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString(PASSWORD))));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void protectedEndpointWithGarbageTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookIdentical() throws Exception {
        String email = registerNewUser();

        String wrong = postJson("/api/v1/auth/login", loginBody(email, "Wrong-pass-123"))
                .getResponse().getContentAsString();
        String unknown = postJson("/api/v1/auth/login", loginBody("nobody-" + UUID.randomUUID() + "@example.com", PASSWORD))
                .getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(wrong, "$.detail"))
                .isEqualTo(JsonPath.read(unknown, "$.detail"));
        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(wrong, "$.code"))
                .isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void weakPasswordIsRejectedWithoutEchoingIt() throws Exception {
        String weak = "short1";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "weak-" + UUID.randomUUID() + "@example.com",
                                "password", weak, "fullName", "Weak")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("password"))
                .andExpect(content().string(not(containsString(weak))));
    }

    @Test
    void duplicateRegistrationReturns409() throws Exception {
        String email = registerNewUser();
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", PASSWORD, "fullName", "Again")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void refreshRotatesAndReuseIsRejected() throws Exception {
        String email = registerNewUser();
        MvcResult login = postJson("/api/v1/auth/login", loginBody(email, PASSWORD));
        String refresh1 = field(login, "$.refreshToken");

        MvcResult refreshed = postJson("/api/v1/auth/refresh", json("refreshToken", refresh1));
        org.assertj.core.api.Assertions.assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);

        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refresh1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void logoutReturns204AndEndsTheSession() throws Exception {
        String email = registerNewUser();
        String refresh = field(postJson("/api/v1/auth/login", loginBody(email, PASSWORD)), "$.refreshToken");

        mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refresh)))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refresh)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotReachAdminEndpointButAdminCan() throws Exception {
        String customerToken = field(postJson("/api/v1/auth/login",
                loginBody(DevDataSeeder.CUSTOMER_EMAIL, DevDataSeeder.DEV_PASSWORD)), "$.accessToken");
        String adminToken = field(postJson("/api/v1/auth/login",
                loginBody(DevDataSeeder.ADMIN_EMAIL, DevDataSeeder.DEV_PASSWORD)), "$.accessToken");

        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("passwordHash"))));
    }
}
