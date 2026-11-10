package backend.controller;

import backend.dto.AdminProductResponse;
import backend.dto.PageResponse;
import backend.dto.ProductRequest;
import backend.repository.ProductSort;
import backend.service.CatalogQuery;
import backend.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Administrator product management. Guarded by the {@code /api/v1/admin/**} URL rule and
 * {@code @PreAuthorize} (defence in depth). Vendor-scoped product management arrives with store onboarding (Phase 5).
 * Responses are never cached.
 */
@RestController
@RequestMapping("/api/v1/admin/products")
@Tag(name = "Admin - Products", description = "Create, edit and deactivate products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List products including inactive ones")
    public PageResponse<AdminProductResponse> list(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") @Size(max = 80) String category,
            @RequestParam(required = false) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") @Size(max = 80) String store,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "NEWEST") ProductSort sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return productService.searchAdmin(
                new CatalogQuery(q, category, null, null, null, null, false, sort, page, size, store), active);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product (any state)")
    @ApiResponse(responseCode = "404", description = "Product not found")
    public AdminProductResponse get(@PathVariable @Positive Long id) {
        return productService.getAdmin(id);
    }

    @PostMapping
    @Operation(summary = "Create a product")
    @ApiResponse(responseCode = "201", description = "Created; Location header points to the new product")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    public ResponseEntity<AdminProductResponse> create(@Valid @RequestBody ProductRequest request) {
        AdminProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a product's editable fields")
    @ApiResponse(responseCode = "404", description = "Product not found")
    public AdminProductResponse update(@PathVariable @Positive Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a product (soft delete)")
    @ApiResponse(responseCode = "204", description = "Product hidden from the public catalog")
    @ApiResponse(responseCode = "404", description = "Product not found")
    public void deactivate(@PathVariable @Positive Long id) {
        productService.deactivate(id);
    }
}
