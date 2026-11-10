package backend.controller;

import backend.dto.PageResponse;
import backend.dto.ProductResponse;
import backend.exception.ResourceNotFoundException;
import backend.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the product endpoints' HTTP behaviour and the global error contract with the real
 * security chain and filters, while the service is mocked (full catalog behaviour is covered by CatalogApiTest).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Test
    void listIsPublicAndReturnsPageEnvelope() throws Exception {
        ProductResponse p = new ProductResponse(1L, "Test", null, null, new BigDecimal("10.00"), null, null, "LKR",
                "u", 1L, "Cat", "cat", 4.0, 3, true, false, "ShopKart", null);
        when(productService.searchPublic(any())).thenReturn(PageResponse.of(List.of(p), 0, 12, 1));

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Test"))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void unknownProductReturns404Problem() throws Exception {
        when(productService.getPublic(99L)).thenThrow(new ResourceNotFoundException("Product", 99L));

        mockMvc.perform(get("/api/v1/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.traceId").value(notNullValue()))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()));
    }

    @Test
    void nonPositiveIdReturns400WithFieldIssues() throws Exception {
        mockMvc.perform(get("/api/v1/products/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void unauthenticatedWriteIsRejectedWith401() throws Exception {
        mockMvc.perform(post("/api/v1/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void authenticatedWrongMethodReturns405() throws Exception {
        mockMvc.perform(post("/api/v1/products").with(jwt()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unexpectedErrorReturns500WithoutLeakingDetails() throws Exception {
        when(productService.searchPublic(any())).thenThrow(new IllegalStateException("db password is hunter2"));

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("hunter2"))));
    }

    @Test
    void echoesCorrelationIdHeader() throws Exception {
        when(productService.searchPublic(any())).thenReturn(PageResponse.of(List.of(), 0, 12, 0));

        mockMvc.perform(get("/api/v1/products").header("X-Correlation-Id", "trace-12345"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "trace-12345"));
    }
}
