package backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Admin payload for creating or fully replacing a product (PUT semantics: send every field).
 * {@code featured} defaults to false and {@code active} to true when omitted.
 * Cross-field rules (originalPrice &gt;= price, category exists) are checked in the service.
 */
public record ProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @Size(max = 80) String brand,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal originalPrice,
        @NotNull @Positive Long categoryId,
        @NotBlank @Pattern(regexp = ValidationPatterns.IMAGE_URL, message = "must be an https URL or a site-relative path") String imageUrl,
        @NotNull @Min(0) @Max(1_000_000) Integer stock,
        Boolean featured,
        Boolean active) {
}
