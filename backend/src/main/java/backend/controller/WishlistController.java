package backend.controller;

import backend.dto.WishlistItemResponse;
import backend.security.CurrentUser;
import backend.service.WishlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in user's wishlist. Adding and removing are idempotent (PUT / DELETE). */
@RestController
@RequestMapping("/api/v1/wishlist")
@Tag(name = "Wishlist", description = "Saved products")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    @Operation(summary = "My wishlist, most recently added first")
    public List<WishlistItemResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return wishlistService.list(CurrentUser.id(jwt));
    }

    @PutMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Save a product (no error if already saved)")
    @ApiResponse(responseCode = "404", description = "Product not found or inactive")
    @ApiResponse(responseCode = "409", description = "Wishlist is full")
    public void add(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long productId) {
        wishlistService.add(CurrentUser.id(jwt), productId);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a product (no error if not saved)")
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long productId) {
        wishlistService.remove(CurrentUser.id(jwt), productId);
    }
}
