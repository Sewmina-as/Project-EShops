package backend.store;

import backend.support.ApiClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the store application, approval, suspension and the role/ownership rules around them. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class StoreApiTest {

    @Autowired
    private MockMvc mvc;

    private static String storeBody(String name) {
        return "{\"name\":\"" + name + "\",\"description\":\"A shop\"}";
    }

    private static String uniqueName() {
        return "Shop " + UUID.randomUUID().toString().substring(0, 8);
    }

    private String applyForStore(String bearer, String name) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/vendor/store").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody(name)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    private void setStatus(String admin, String storeId, String status, int expected) throws Exception {
        mvc.perform(put("/api/v1/admin/stores/" + storeId + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().is(expected));
    }

    @Test
    void applicationApprovalAndTheVendorRole() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Customer applicant = api.newCustomer();
        String name = uniqueName();
        String storeId = applyForStore(applicant.bearer(), name);

        // One store per user; applicants cannot use vendor tools or appear publicly yet.
        mvc.perform(post("/api/v1/vendor/store").header("Authorization", applicant.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody(uniqueName())))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/vendor/store").header("Authorization", applicant.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value(name));
        mvc.perform(get("/api/v1/vendor/products").header("Authorization", applicant.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/vendor/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/stores/" + name.toLowerCase().replace(' ', '-'))).andExpect(status().isNotFound());

        // Admin queue and rules.
        mvc.perform(get("/api/v1/admin/stores?status=PENDING&size=100").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[*].id", hasItem(storeId)));
        mvc.perform(get("/api/v1/admin/stores").header("Authorization", applicant.bearer()))
                .andExpect(status().isForbidden());
        setStatus(admin, storeId, "SUSPENDED", 409); // cannot suspend a store that was never approved

        setStatus(admin, storeId, "ACTIVE", 200);

        // The role only reaches tokens issued after approval.
        mvc.perform(get("/api/v1/vendor/products").header("Authorization", applicant.bearer()))
                .andExpect(status().isForbidden());
        String vendorBearer = api.login(applicant.email(), ApiClient.PASSWORD);
        mvc.perform(get("/api/v1/vendor/products").header("Authorization", vendorBearer))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/stores/" + name.toLowerCase().replace(' ', '-')))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value(name));
    }

    @Test
    void rejectedStoresCanBeCorrectedAndResubmitted() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        var applicant = api.newCustomer();
        String storeId = applyForStore(applicant.bearer(), uniqueName());

        setStatus(admin, storeId, "REJECTED", 200);
        mvc.perform(get("/api/v1/vendor/store").header("Authorization", applicant.bearer()))
                .andExpect(status().isUnauthorized());
        String bearer = api.login(applicant.email(), ApiClient.PASSWORD);
        mvc.perform(get("/api/v1/vendor/store").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));

        mvc.perform(put("/api/v1/vendor/store").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody("Better description shop")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void suspendingAStoreHidesItsProductsAndEndsTheVendorsAccess() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor vendor = api.newVendor(admin);
        long product = api.newVendorProduct(vendor.bearer(), "100.00", 5);
        ApiClient.Session session = api.loginSession(vendor.email(), ApiClient.PASSWORD);
        mvc.perform(get("/api/v1/products/" + product)).andExpect(status().isOk());

        setStatus(admin, vendor.storeId(), "SUSPENDED", 200);

        mvc.perform(get("/api/v1/products/" + product)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/products?store=" + vendor.slug())).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/v1/stores/" + vendor.slug())).andExpect(status().isNotFound());
        // The vendor's existing tokens stop working immediately (token version bumped), not just after they expire.
        mvc.perform(get("/api/v1/vendor/products").header("Authorization", session.bearer()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + session.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());

        // Reinstating restores access, but products stay hidden until the vendor re-enables them.
        setStatus(admin, vendor.storeId(), "ACTIVE", 200);
        String fresh = api.login(vendor.email(), ApiClient.PASSWORD);
        mvc.perform(get("/api/v1/vendor/products/" + product).header("Authorization", fresh))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/v1/products/" + product)).andExpect(status().isNotFound());
    }

    @Test
    void invalidAndDuplicateApplicationsAreRejected() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String first = api.newCustomer().bearer();
        String second = api.newCustomer().bearer();
        String name = uniqueName();
        applyForStore(first, name);

        mvc.perform(post("/api/v1/vendor/store").header("Authorization", second)
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody(name.toUpperCase())))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/vendor/store").header("Authorization", second)
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody("")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post("/api/v1/vendor/store").header("Authorization", second)
                        .contentType(MediaType.APPLICATION_JSON).content(storeBody("!!!")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/vendor/store").header("Authorization", second)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/stores/BAD_SLUG")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/stores/definitely-not-a-store")).andExpect(status().isNotFound());
    }

    @Test
    void unknownStoresCannotBeApprovedAndTheActiveFilterWorks() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        mvc.perform(put("/api/v1/admin/stores/" + UUID.randomUUID() + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\",\"note\":\"x\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/stores?status=ACTIVE&size=100").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].status", not(hasItem("PENDING"))));
    }
}
