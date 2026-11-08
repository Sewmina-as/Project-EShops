package backend.dto;

import backend.model.BannerPlacement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Admin payload for creating or replacing a banner. {@code linkUrl} must be a site-relative path and
 * {@code imageUrl} an https URL or relative path (see {@link ValidationPatterns}).
 * {@code displayOrder} defaults to 0 and {@code active} to true; {@code endsAt} must be after {@code startsAt}.
 */
public record BannerRequest(
        @NotNull BannerPlacement placement,
        @Size(max = 40) String badge,
        @NotBlank @Size(max = 120) String title,
        @Size(max = 200) String subtitle,
        @NotBlank @Size(max = 40) String buttonText,
        @NotBlank @Pattern(regexp = ValidationPatterns.SAFE_LINK, message = "must be a site-relative path such as /category/fashion") String linkUrl,
        @NotBlank @Pattern(regexp = ValidationPatterns.IMAGE_URL, message = "must be an https URL or a site-relative path") String imageUrl,
        @Pattern(regexp = ValidationPatterns.HEX_COLOR, message = "must look like #FDF2E9") String backgroundColor,
        @Min(0) @Max(10_000) Integer displayOrder,
        Boolean active,
        Instant startsAt,
        Instant endsAt) {
}
