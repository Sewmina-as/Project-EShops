package backend.wishlist;

import backend.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the wishlist. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class WishlistApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void wishlistRequiresLogin() throws Exception {
        mvc.perform(get("/api/v1/wishlist")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/wishlist/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void addListAndRemoveAreIdempotentAndNewestFirst() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String token = api.newCustomer().bearer();

        mvc.perform(put("/api/v1/wishlist/1").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/wishlist/1").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/wishlist/2").header("Authorization", token)).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/wishlist").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].product.id").value(2))
                .andExpect(jsonPath("$[1].product.id").value(1))
                .andExpect(jsonPath("$[0].addedAt").exists())
                .andExpect(jsonPath("$[0].product.name").exists());

        mvc.perform(delete("/api/v1/wishlist/2").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/wishlist/2").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/wishlist").header("Authorization", token))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unknownInactiveAndOtherUsersProductsBehaveSensibly() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        String owner = api.newCustomer().bearer();
        String other = api.newCustomer().bearer();
        long product = api.newProduct(admin, "100.00", 5);

        mvc.perform(put("/api/v1/wishlist/99999").header("Authorization", owner)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/wishlist/31").header("Authorization", owner)).andExpect(status().isNotFound()); // inactive
        mvc.perform(put("/api/v1/wishlist/0").header("Authorization", owner)).andExpect(status().isBadRequest());

        mvc.perform(put("/api/v1/wishlist/" + product).header("Authorization", owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/wishlist").header("Authorization", other)).andExpect(jsonPath("$.length()").value(0));

        // A product deactivated after it was saved disappears from the list.
        mvc.perform(delete("/api/v1/admin/products/" + product).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/wishlist").header("Authorization", owner))
                .andExpect(jsonPath("$[*].product.id", org.hamcrest.Matchers.not(hasItem((int) product))));
    }
}
