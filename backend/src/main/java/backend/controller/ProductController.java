package backend.controller;

import backend.dto.ProductResponse;
import backend.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public product endpoints for the storefront (home page lists).
 *
 * <p>Replaces {@code ProductListHomePageController}; the base path moved from
 * {@code /products} to {@code /api/v1/products} (URL versioning). The controller only
 * translates HTTP to service calls: no business logic lives here. Parameter constraints
 * are enforced by Spring's built-in method validation (so no class-level @Validated).
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "Browse catalog products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List all products")
    @ApiResponse(responseCode = "200", description = "Products returned")
    public List<ProductResponse> getAllProducts() {
        return productService.getAllProducts();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one product by id")
    @ApiResponse(responseCode = "200", description = "Product returned")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number")
    @ApiResponse(responseCode = "404", description = "Product not found")
    public ProductResponse getProductById(@PathVariable @Positive Long id) {
        return productService.getProductById(id);
    }
}
