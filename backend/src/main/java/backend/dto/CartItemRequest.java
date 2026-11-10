package backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Adds a product to the cart (or one entry of a guest-cart merge). The per-line maximum is enforced in the service. */
public record CartItemRequest(
        @NotNull @Positive Long productId,
        @NotNull @Min(1) @Max(100) Integer quantity) {
}
