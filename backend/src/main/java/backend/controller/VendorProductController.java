package backend.controller;

import backend.dto.AdminProductResponse;
import backend.dto.PageResponse;
import backend.dto.ProductRequest;
import backend.repository.ProductSort;
import backend.security.CurrentUser;
import backend.service.CatalogQuery;
import backend.service.VendorProductService;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
 * Product management for vendors (VENDOR role and an ACTIVE store). Works only on the caller's own store's products.
 * Responses are never cached.
 */
@RestController
@RequestMapping("/api/v1/vendor/products")
@Tag(name = "Vendor - Products", description = "Manage my store's products")
@PreAuthorize("hasRole('VENDOR')")
public class VendorProductController {

    private final VendorProductService vendorProducts;

    public VendorProductController(VendorProductService vendorProducts) {
        this.vendorProducts = vendorProducts;
    }

    @GetMapping
    @Operation(summary = "My products including inactive ones")
    public PageResponse<AdminProductResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") @Size(max = 80) String category,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "NEWEST") ProductSort sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return vendorProducts.list(CurrentUser.id(jwt),
                new CatalogQuery(q, category, null, null, null, null, false, sort, page, size, null), active);
    }

    @GetMapping("/{id}")
    @Operation(summary = "One of my products")
    @ApiResponse(responseCode = "404", description = "Not found, or not my product")
    public AdminProductResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id) {
        return vendorProducts.get(CurrentUser.id(jwt), id);
    }

    @PostMapping
    @Operation(summary = "Create a product in my store")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<AdminProductResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                       @Valid @RequestBody ProductRequest request) {
        AdminProductResponse created = vendorProducts.create(CurrentUser.id(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace one of my products' editable fields (send every field)")
    @ApiResponse(responseCode = "404", description = "Not found, or not my product")
    public AdminProductResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                                       @Valid @RequestBody ProductRequest request) {
        return vendorProducts.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate one of my products (soft delete)")
    @ApiResponse(responseCode = "404", description = "Not found, or not my product")
    public void deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id) {
        vendorProducts.deactivate(CurrentUser.id(jwt), id);
    }
}
