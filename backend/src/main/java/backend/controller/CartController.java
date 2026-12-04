package backend.controller;

import backend.dto.CartItemRequest;
import backend.dto.CartResponse;
import backend.dto.MergeCartRequest;
import backend.dto.SetQuantityRequest;
import backend.security.CurrentUser;
import backend.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in user's cart. Every endpoint needs a valid access token and only ever touches the
 * caller's own cart (the user id comes from the token, never from the URL). Responses are never cached.
 * Mutating endpoints return the updated cart so the UI needs no second request.
 */
@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart", description = "Shopping cart of the signed-in user")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "Get the cart with current prices, availability and totals")
    public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return cartService.view(CurrentUser.id(jwt));
    }

    @PostMapping("/items")
    @Operation(summary = "Add a product (quantities merge with an existing line)")
    @ApiResponse(responseCode = "400", description = "Quantity or cart-size limit exceeded")
    @ApiResponse(responseCode = "404", description = "Product not found or inactive")
    @ApiResponse(responseCode = "409", description = "Not enough stock")
    public CartResponse addItem(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CartItemRequest request) {
        return cartService.add(CurrentUser.id(jwt), request.productId(), request.quantity());
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Set the exact quantity of an item in the cart")
    @ApiResponse(responseCode = "404", description = "Item is not in the cart")
    @ApiResponse(responseCode = "409", description = "Not enough stock")
    public CartResponse setQuantity(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long productId,
                                    @Valid @RequestBody SetQuantityRequest request) {
        return cartService.setQuantity(CurrentUser.id(jwt), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove an item (idempotent)")
    public CartResponse removeItem(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long productId) {
        return cartService.remove(CurrentUser.id(jwt), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Empty the cart")
    public void clear(@AuthenticationPrincipal Jwt jwt) {
        cartService.clear(CurrentUser.id(jwt));
    }

    @PostMapping("/merge")
    @Operation(summary = "Merge a guest cart after login",
            description = "Unavailable products are skipped and quantities are reduced to the allowed maximum.")
    public CartResponse merge(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MergeCartRequest request) {
        return cartService.merge(CurrentUser.id(jwt), request.items(), Boolean.TRUE.equals(request.keepHighestQuantity()));
    }
}
