package backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** The guest cart kept in the browser, sent once after login so it can be merged into the server cart. */
public record MergeCartRequest(@NotNull @Size(max = 50) List<@Valid @NotNull CartItemRequest> items, Boolean keepHighestQuantity) {
}
