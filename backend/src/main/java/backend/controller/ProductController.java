package backend.controller;

import backend.dto.PageResponse;
import backend.dto.ProductResponse;
import backend.repository.ProductSort;
import backend.service.CatalogQuery;
import backend.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * Public product endpoints for the storefront. Read-only, no authentication, cached for 60 seconds.
 *
 * <p>The list endpoint is paged and filterable; {@code /featured} and {@code /best-selling} return
 * plain arrays for the home-page sections. Constraint annotations on parameters are enforced by
 * Spring's built-in method validation (so no class-level {@code @Validated}); violations become
 * 400 VALIDATION_FAILED responses.
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "Browse and search the catalog")
@SecurityRequirements
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Search products (paged)",
            description = "All filters are optional and combinable. sort: NEWEST, PRICE_ASC, PRICE_DESC, RATING, POPULAR, NAME_ASC.")
    @ApiResponse(responseCode = "200", description = "A page of products")
    @ApiResponse(responseCode = "400", description = "Invalid filter, page or size")
    public ResponseEntity<PageResponse<ProductResponse>> search(
            @Parameter(description = "Words that must all appear in name, brand or description")
            @RequestParam(required = false) @Size(max = 100) String q,
            @Parameter(description = "Category slug, e.g. electronics")
            @RequestParam(required = false) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") @Size(max = 80) String category,
            @RequestParam(required = false) @PositiveOrZero BigDecimal minPrice,
            @RequestParam(required = false) @PositiveOrZero BigDecimal maxPrice,
            @RequestParam(required = false) @DecimalMin("0") @DecimalMax("5") BigDecimal minRating,
            @Parameter(description = "Store slug: only products sold by this store")
            @RequestParam(required = false) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") @Size(max = 80) String store,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(defaultValue = "false") boolean inStock,
            @RequestParam(defaultValue = "NEWEST") ProductSort sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {

        PageResponse<ProductResponse> body = productService.searchPublic(
                new CatalogQuery(q, category, minPrice, maxPrice, minRating, featured, inStock, sort, page, size, store));
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(body);
    }

    @GetMapping("/featured")
    @Operation(summary = "Featured products for the home page")
    public ResponseEntity<List<ProductResponse>> featured(
            @RequestParam(defaultValue = "8") @Min(1) @Max(24) int limit) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(productService.featured(limit));
    }

    @GetMapping("/best-selling")
    @Operation(summary = "Best selling products for the home page")
    public ResponseEntity<List<ProductResponse>> bestSelling(
            @RequestParam(defaultValue = "8") @Min(1) @Max(24) int limit) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(productService.bestSelling(limit));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one product by id")
    @ApiResponse(responseCode = "200", description = "Product returned")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number")
    @ApiResponse(responseCode = "404", description = "Product not found or inactive")
    public ResponseEntity<ProductResponse> getById(@PathVariable @Positive Long id) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(productService.getPublic(id));
    }
}
