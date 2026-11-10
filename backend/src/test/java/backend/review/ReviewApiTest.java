package backend.review;

import backend.support.ApiClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of reviews: verified purchase rule, rating statistics, ownership, public listing. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class ReviewApiTest {

    @Autowired
    private MockMvc mvc;

    private static String review(int rating, String comment) {
        return "{\"rating\":" + rating + ",\"title\":\"Title\",\"comment\":\"" + comment + "\"}";
    }

    private MvcResult postReview(String bearer, long productId, int rating) throws Exception {
        return mvc.perform(post("/api/v1/products/" + productId + "/reviews").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(review(rating, "Works well and arrived fast.")))
                .andReturn();
    }

    private void assertProductRating(long productId, double rating, int count) throws Exception {
        mvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(rating))
                .andExpect(jsonPath("$.reviewCount").value(count));
    }

    @Test
    void onlyCustomersWhoReceivedTheProductMayReview() throws Exception {
        ApiClient api = new ApiClient(mvc);
        long product = api.newProduct(api.admin(), "100.00", 5);
        String buyerWithoutPurchase = api.newCustomer().bearer();

        assertThat(postReview(buyerWithoutPurchase, product, 5).getResponse().getStatus()).isEqualTo(403);
        mvc.perform(post("/api/v1/products/" + product + "/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content(review(5, "Great product, really.")))
                .andExpect(status().isUnauthorized());
        assertThat(postReview(buyerWithoutPurchase, 99999, 5).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void ratingStatisticsFollowEveryCreateEditAndDelete() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        long product = api.newProduct(admin, "100.00", 5);
        ApiClient.Customer a = api.newCustomer("Ada Lovelace");
        ApiClient.Customer b = api.newCustomer();
        api.buyAndDeliver(admin, a.bearer(), product);
        api.buyAndDeliver(admin, b.bearer(), product);
        assertProductRating(product, 0.0, 0);

        MvcResult first = postReview(a.bearer(), product, 5);
        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat((String) JsonPath.read(first.getResponse().getContentAsString(), "$.authorName"))
                .isEqualTo("Ada L.");
        String firstId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");
        assertProductRating(product, 5.0, 1);

        MvcResult second = postReview(b.bearer(), product, 3);
        String secondId = JsonPath.read(second.getResponse().getContentAsString(), "$.id");
        assertProductRating(product, 4.0, 2);

        mvc.perform(put("/api/v1/reviews/" + secondId).header("Authorization", b.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review(1, "Changed my mind about it.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(1));
        assertProductRating(product, 3.0, 2);

        mvc.perform(delete("/api/v1/reviews/" + firstId).header("Authorization", admin))   // admin moderation
                .andExpect(status().isNoContent());
        assertProductRating(product, 1.0, 1);

        mvc.perform(delete("/api/v1/reviews/" + secondId).header("Authorization", b.bearer()))
                .andExpect(status().isNoContent());
        assertProductRating(product, 0.0, 0);
    }

    @Test
    void oneReviewPerCustomerAndValidationAndOwnership() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        long product = api.newProduct(admin, "100.00", 5);
        ApiClient.Customer author = api.newCustomer();
        ApiClient.Customer other = api.newCustomer();
        api.buyAndDeliver(admin, author.bearer(), product);

        MvcResult created = postReview(author.bearer(), product, 4);
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        assertThat(postReview(author.bearer(), product, 2).getResponse().getStatus()).isEqualTo(409);

        mvc.perform(post("/api/v1/products/" + product + "/reviews").header("Authorization", author.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review(6, "Rating out of range.")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post("/api/v1/products/" + product + "/reviews").header("Authorization", author.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review(3, "   ")))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/v1/reviews/" + id).header("Authorization", other.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review(1, "Trying to edit someone else.")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/reviews/" + id).header("Authorization", other.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/reviews/00000000-0000-0000-0000-000000000000")
                        .header("Authorization", author.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void listingIsPublicSortedPagedAndHidesAuthorIdentity() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        long product = api.newProduct(admin, "100.00", 5);
        ApiClient.Customer a = api.newCustomer();
        ApiClient.Customer b = api.newCustomer();
        api.buyAndDeliver(admin, a.bearer(), product);
        api.buyAndDeliver(admin, b.bearer(), product);
        postReview(a.bearer(), product, 2);
        postReview(b.bearer(), product, 5);

        mvc.perform(get("/api/v1/products/" + product + "/reviews?sort=rating_desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].rating").value(5))
                .andExpect(jsonPath("$.items[1].rating").value(2))
                .andExpect(content().string(not(containsString("userId"))))
                .andExpect(content().string(not(containsString(a.email()))));

        mvc.perform(get("/api/v1/products/" + product + "/reviews?size=1&page=1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));

        mvc.perform(get("/api/v1/products/" + product + "/reviews?size=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products/99999/reviews")).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/reviews/mine").header("Authorization", a.bearer()))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].rating").value(2));
    }
}
