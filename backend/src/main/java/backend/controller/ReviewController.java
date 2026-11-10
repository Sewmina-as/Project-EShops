package backend.controller;

import backend.dto.PageResponse;
import backend.dto.ReviewRequest;
import backend.dto.ReviewResponse;
import backend.repository.ReviewSort;
import backend.security.CurrentUser;
import backend.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import java.util.UUID;

/** Product reviews. Reading is public; writing needs a token and a delivered purchase. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews", description = "Ratings and reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/products/{productId}/reviews")
    @Operation(summary = "Reviews of a product (public, paged)", description = "sort: NEWEST, RATING_DESC, RATING_ASC")
    @ApiResponse(responseCode = "404", description = "Product not found or inactive")
    public PageResponse<ReviewResponse> list(
            @PathVariable @Positive Long productId,
            @RequestParam(defaultValue = "NEWEST") ReviewSort sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return reviewService.listForProduct(productId, sort, page, size);
    }

    @PostMapping("/products/{productId}/reviews")
    @Operation(summary = "Review a product I have received")
    @ApiResponse(responseCode = "201", description = "Review created")
    @ApiResponse(responseCode = "403", description = "No delivered order contains this product")
    @ApiResponse(responseCode = "409", description = "Already reviewed")
    public ResponseEntity<ReviewResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long productId,
                                                 @Valid @RequestBody ReviewRequest request) {
        ReviewResponse created = reviewService.create(CurrentUser.id(jwt), productId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/v1/reviews/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/reviews/mine")
    @Operation(summary = "My reviews, newest first")
    public PageResponse<ReviewResponse> mine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return reviewService.listMine(CurrentUser.id(jwt), page, size);
    }

    @PutMapping("/reviews/{id}")
    @Operation(summary = "Replace my review")
    @ApiResponse(responseCode = "403", description = "Not my review")
    @ApiResponse(responseCode = "404", description = "Review not found")
    public ReviewResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                 @Valid @RequestBody ReviewRequest request) {
        return reviewService.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete my review (administrators can delete any review)")
    @ApiResponse(responseCode = "403", description = "Not my review")
    @ApiResponse(responseCode = "404", description = "Review not found")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        reviewService.delete(CurrentUser.id(jwt), CurrentUser.isAdmin(jwt), id);
    }
}
