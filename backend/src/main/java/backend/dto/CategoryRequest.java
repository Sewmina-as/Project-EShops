package backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin payload for creating or replacing a category. If {@code slug} is omitted it is derived
 * from the name. {@code displayOrder} defaults to 0 and {@code active} to true.
 */
public record CategoryRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 80) @Pattern(regexp = ValidationPatterns.SLUG, message = "must be lower-case letters, digits and dashes") String slug,
        @Pattern(regexp = ValidationPatterns.IMAGE_URL, message = "must be an https URL or a site-relative path") String imageUrl,
        @Min(0) @Max(10_000) Integer displayOrder,
        Boolean active) {
}
