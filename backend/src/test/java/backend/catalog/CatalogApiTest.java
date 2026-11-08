package backend.catalog;

import backend.config.DevDataSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of the catalog API (public reads, filtering, paging, admin management) against
 * the real application with the seeded in-memory data. Assertions are written to tolerate other
 * tests adding data to the shared in-memory store.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class CatalogApiTest {

    @Autowired
    private MockMvc mvc;

    // ------------------------------------------------------------------ helpers

    private String login(String email) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + DevDataSeeder.DEV_PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + JsonPath.<String>read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    private String admin() throws Exception {
        return login(DevDataSeeder.ADMIN_EMAIL);
    }

    private static String productJson(String name, String price, String original, int categoryId, String imageUrl) {
        return """
                {"name":"%s","description":"d","brand":"B","price":%s,"originalPrice":%s,"categoryId":%d,
                 "imageUrl":"%s","stock":5,"featured":false}
                """.formatted(name, price, original, categoryId, imageUrl);
    }

    private static final String GOOD_IMAGE = "https://picsum.photos/seed/test/400/400";

    // ------------------------------------------------------------------ public products

    @Test
    void listDefaultsToFirstPageOf12WithPublicCaching() throws Exception {
        mvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(12))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(30)))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(header().string("Cache-Control", containsString("max-age=60")))
                .andExpect(header().string("Cache-Control", containsString("public")));
    }

    @Test
    void secondPageHonoursSize() throws Exception {
        mvc.perform(get("/api/v1/products?size=5&page=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5));
    }

    @Test
    void invalidPagingIsRejected() throws Exception {
        for (String query : List.of("size=0", "size=51", "page=-1")) {
            mvc.perform(get("/api/v1/products?" + query))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void sortsByPriceAscending() throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/products?sort=price_asc&size=50")).andExpect(status().isOk()).andReturn();
        List<Number> prices = JsonPath.read(r.getResponse().getContentAsString(), "$.items[*].price");
        for (int i = 1; i < prices.size(); i++) {
            assertThat(prices.get(i).doubleValue()).isGreaterThanOrEqualTo(prices.get(i - 1).doubleValue());
        }
    }

    @Test
    void filtersByCategorySlug() throws Exception {
        mvc.perform(get("/api/v1/products?category=electronics&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].category", everyItem(is("Electronics"))))
                .andExpect(jsonPath("$.items[*].categorySlug", everyItem(is("electronics"))));
    }

    @Test
    void unknownCategoryYieldsEmptyPage() throws Exception {
        mvc.perform(get("/api/v1/products?category=does-not-exist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void searchesByText() throws Exception {
        mvc.perform(get("/api/v1/products?q=wireless headphones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", hasItem("Wireless Headphones")));
    }

    @Test
    void inStockFilterExcludesOutOfStockProducts() throws Exception {
        mvc.perform(get("/api/v1/products?inStock=true&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", not(hasItem("RC Racing Car"))));
    }

    @Test
    void invalidPriceRangeIsRejected() throws Exception {
        mvc.perform(get("/api/v1/products?minPrice=500&maxPrice=100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void productDetailIncludesDiscountCurrencyAndCategory() throws Exception {
        mvc.perform(get("/api/v1/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("iPhone 15 Smartphone"))
                .andExpect(jsonPath("$.categorySlug").value("electronics"))
                .andExpect(jsonPath("$.currency").value("LKR"))
                .andExpect(jsonPath("$.discountPercent").value(13))
                .andExpect(jsonPath("$.inStock").value(true))
                .andExpect(jsonPath("$.stock").doesNotExist());
    }

    @Test
    void inactiveProductIsNotFoundPublicly() throws Exception {
        mvc.perform(get("/api/v1/products/31"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void featuredAndBestSellingSections() throws Exception {
        mvc.perform(get("/api/v1/products/featured?limit=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[*].featured", everyItem(is(true))));

        mvc.perform(get("/api/v1/products/best-selling?limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].name").value("Atomic Habits"));

        mvc.perform(get("/api/v1/products/featured?limit=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products/best-selling?limit=100")).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ public categories and banners

    @Test
    void categoriesAreListedWithCounts() throws Exception {
        mvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(8)))
                .andExpect(jsonPath("$[0].slug").value("electronics"))
                .andExpect(jsonPath("$[0].productCount", greaterThanOrEqualTo(1)))
                .andExpect(header().string("Cache-Control", containsString("max-age=300")));

        mvc.perform(get("/api/v1/categories/fashion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fashion"));

        mvc.perform(get("/api/v1/categories/unknown-category"))
                .andExpect(status().isNotFound());
    }

    @Test
    void bannersCanBeFilteredByPlacement() throws Exception {
        mvc.perform(get("/api/v1/banners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(3)));

        mvc.perform(get("/api/v1/banners?placement=hero"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].placement", everyItem(is("HERO"))))
                .andExpect(jsonPath("$[0].title").value("Latest Gadgets For a Smarter You"));

        mvc.perform(get("/api/v1/banners?placement=bogus"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ admin access control

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        mvc.perform(post("/api/v1/admin/products").contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("X", "10.00", "null", 1, GOOD_IMAGE)))
                .andExpect(status().isUnauthorized());

        String customer = login(DevDataSeeder.CUSTOMER_EMAIL);
        mvc.perform(post("/api/v1/admin/products").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("X", "10.00", "null", 1, GOOD_IMAGE)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/categories").header("Authorization", customer))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/banners").header("Authorization", customer))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ admin products

    @Test
    void adminProductLifecycle() throws Exception {
        String token = admin();
        String name = "Test Product " + UUID.randomUUID();

        MvcResult created = mvc.perform(post("/api/v1/admin/products").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, "1500.00", "2000.00", 1, GOOD_IMAGE)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.discountPercent").value(25))
                .andReturn();
        int id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/v1/products/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name));

        mvc.perform(put("/api/v1/admin/products/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, "1000.00", "null", 1, GOOD_IMAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(1000.00));

        mvc.perform(delete("/api/v1/admin/products/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/products/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/products/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void invalidProductPayloadsAreRejected() throws Exception {
        String token = admin();

        mvc.perform(post("/api/v1/admin/products").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Bad", "-5", "null", 1, GOOD_IMAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("price")));

        // Stored-XSS / open-redirect attempts must be refused.
        for (String evil : List.of("javascript:alert(1)", "data:text/html;base64,AAAA", "//evil.example/x.png")) {
            mvc.perform(post("/api/v1/admin/products").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(productJson("Evil", "10.00", "null", 1, evil)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].field", hasItem("imageUrl")));
        }

        mvc.perform(post("/api/v1/admin/products").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Cheaper original", "100.00", "50.00", 1, GOOD_IMAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mvc.perform(post("/api/v1/admin/products").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Unknown category", "100.00", "null", 9999, GOOD_IMAGE)))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ admin categories and banners

    @Test
    void categoryWithProductsCannotBeDeletedButEmptyOneCan() throws Exception {
        String token = admin();

        mvc.perform(delete("/api/v1/admin/categories/1").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        String name = "Temp " + UUID.randomUUID().toString().substring(0, 8);
        MvcResult created = mvc.perform(post("/api/v1/admin/categories").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"displayOrder\":100}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productCount").value(0))
                .andReturn();
        int id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // Same name -> same derived slug -> conflict.
        mvc.perform(post("/api/v1/admin/categories").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"displayOrder\":100}"))
                .andExpect(status().isConflict());

        mvc.perform(delete("/api/v1/admin/categories/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
    }

    @Test
    void bannerLifecycleAndValidation() throws Exception {
        String token = admin();
        String body = """
                {"placement":"PROMO","badge":"SALE","title":"Test banner","subtitle":"s","buttonText":"Go",
                 "linkUrl":"/category/sports","imageUrl":"https://picsum.photos/seed/b/600/300",
                 "backgroundColor":"#112233","displayOrder":9,"active":true}
                """;
        MvcResult created = mvc.perform(post("/api/v1/admin/banners").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        int id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/v1/banners?placement=promo"))
                .andExpect(jsonPath("$[*].title", hasItem("Test banner")));

        // An absolute / script link is refused.
        mvc.perform(post("/api/v1/admin/banners").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("/category/sports", "javascript:alert(1)")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("linkUrl")));

        mvc.perform(delete("/api/v1/admin/banners/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/banners/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }
}
