package backend.controller;

import backend.dto.StorePublicResponse;
import backend.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public store page data. Products of a store: {@code GET /api/v1/products?store=<slug>}. */
@RestController
@RequestMapping("/api/v1/stores")
@Tag(name = "Stores", description = "Public store information")
@SecurityRequirements
public class StoreController {

    private final StoreService storeService;

    public StoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get an active store by slug")
    @ApiResponse(responseCode = "404", description = "No active store with this slug")
    public ResponseEntity<StorePublicResponse> get(
            @PathVariable @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") String slug) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(storeService.getPublicBySlug(slug));
    }
}
