package backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Sets the exact quantity of an item already in the cart. Use DELETE to remove it. */
public record SetQuantityRequest(@NotNull @Min(1) @Max(100) Integer quantity) {
}
