package backend.controller;

import backend.dto.CategoryResponse;
import backend.service.CategoryService;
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

import java.util.List;

/** Public category endpoints (menu bar and category row). Cached for 5 minutes. */
@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Categories", description = "Product categories")
@SecurityRequirements
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List active categories with product counts")
    public ResponseEntity<List<CategoryResponse>> list() {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATEGORIES).body(categoryService.listPublic());
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get one category by slug")
    @ApiResponse(responseCode = "404", description = "Category not found or inactive")
    public ResponseEntity<CategoryResponse> getBySlug(
            @PathVariable @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") String slug) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATEGORIES).body(categoryService.getPublicBySlug(slug));
    }
}
