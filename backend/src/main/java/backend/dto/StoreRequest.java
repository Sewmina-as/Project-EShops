package backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Store application or profile update. The store's URL slug is derived from the name when it is first created and never changes. */
public record StoreRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 500) String description) {
}
