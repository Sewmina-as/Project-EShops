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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of vendor product management: ownership isolation, public seller info, admin visibility. */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class VendorProductApiTest {

    @Autowired
    private MockMvc mvc;

    private static String productJson(String name, String price) {
        return """
                {"name":"%s","description":"d","brand":"B","price":%s,"categoryId":1,
                 "imageUrl":"https://picsum.photos/seed/v/400/400","stock":7,"active":true}
                """.formatted(name, price);
    }

    @Test
    void vendorProductsCarryTheSellerAndAppearInTheStorefront() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor vendor = api.newVendor(admin);

        MvcResult created = mvc.perform(post("/api/v1/vendor/products").header("Authorization", vendor.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Vendor lamp", "1500.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storeId").value(vendor.storeId()))
                .andExpect(jsonPath("$.storeName").value(vendor.storeName()))
                .andReturn();
        long id = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(get("/api/v1/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.soldBy").value(vendor.storeName()))
                .andExpect(jsonPath("$.storeSlug").value(vendor.slug()));
        mvc.perform(get("/api/v1/products?store=" + vendor.slug()))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value((int) id));
        mvc.perform(get("/api/v1/products/1"))
                .andExpect(jsonPath("$.soldBy").value("ShopKart"))
                .andExpect(jsonPath("$.storeSlug").doesNotExist());

        // Administrators see every seller's products and can edit them without taking them over.
        mvc.perform(get("/api/v1/admin/products?store=" + vendor.slug()).header("Authorization", admin))
                .andExpect(jsonPath("$.items[0].storeName").value(vendor.storeName()));
        mvc.perform(put("/api/v1/admin/products/" + id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Vendor lamp (edited)", "1400.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storeId").value(vendor.storeId()));
    }

    @Test
    void vendorsCannotTouchOtherSellersProducts() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor a = api.newVendor(admin);
        ApiClient.Vendor b = api.newVendor(admin);
        long aProduct = api.newVendorProduct(a.bearer(), "100.00", 5);
        String path = "/api/v1/vendor/products/";

        mvc.perform(get(path + aProduct).header("Authorization", b.bearer())).andExpect(status().isNotFound());
        mvc.perform(put(path + aProduct).header("Authorization", b.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Hijacked", "1.00")))
                .andExpect(status().isNotFound());
        mvc.perform(delete(path + aProduct).header("Authorization", b.bearer())).andExpect(status().isNotFound());
        mvc.perform(get(path + "1").header("Authorization", a.bearer())).andExpect(status().isNotFound()); // platform product
        mvc.perform(get("/api/v1/vendor/products").header("Authorization", b.bearer()))
                .andExpect(jsonPath("$.totalItems").value(0));

        mvc.perform(get("/api/v1/products/" + aProduct)).andExpect(jsonPath("$.name").exists()); // untouched
    }

    @Test
    void vendorLifecycleDeactivationAndValidation() throws Exception {
        ApiClient api = new ApiClient(mvc);
        ApiClient.Vendor vendor = api.newVendor(api.admin());
        long id = api.newVendorProduct(vendor.bearer(), "100.00", 5);

        mvc.perform(put("/api/v1/vendor/products/" + id).header("Authorization", vendor.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Renamed", "120.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"));

        mvc.perform(post("/api/v1/vendor/products").header("Authorization", vendor.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Bad price", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(delete("/api/v1/vendor/products/" + id).header("Authorization", vendor.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/products/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/vendor/products?active=false").header("Authorization", vendor.bearer()))
                .andExpect(jsonPath("$.items[*].id", hasItem((int) id)));
    }

    @Test
    void customersCannotUseVendorEndpointsAndVendorsCannotReviewTheirOwnProducts() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor vendor = api.newVendor(admin);
        long id = api.newVendorProduct(vendor.bearer(), "100.00", 5);
        String customer = api.newCustomer().bearer();

        mvc.perform(post("/api/v1/vendor/products").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("Nope", "10.00")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/vendor/orders").header("Authorization", customer)).andExpect(status().isForbidden());

        // A vendor may buy from their own store, but may not review the product.
        api.buyAndDeliver(admin, vendor.bearer(), id);
        mvc.perform(post("/api/v1/products/" + id + "/reviews").header("Authorization", vendor.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Best product ever made, honestly.\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You cannot review your own products."));
        assertThat(api.stockOf(admin, id)).isEqualTo(4);
    }
}
