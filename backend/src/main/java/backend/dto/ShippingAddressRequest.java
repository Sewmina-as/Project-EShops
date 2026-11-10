package backend.dto;

import backend.model.ShippingAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Delivery address entered at checkout. {@code country} is an ISO-3166 alpha-2 code and defaults to LK.
 */
public record ShippingAddressRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "must be a valid phone number") String phone,
        @NotBlank @Size(max = 150) String line1,
        @Size(max = 150) String line2,
        @NotBlank @Size(max = 80) String city,
        @Size(max = 80) String district,
        @Pattern(regexp = "^[A-Za-z0-9 -]{0,12}$", message = "must be at most 12 letters, digits, spaces or dashes") String postalCode,
        @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be a 2-letter country code") String country) {

    /** @return the immutable domain copy with trimmed values and a default country */
    public ShippingAddress toModel() {
        return new ShippingAddress(fullName.trim(), phone.trim(), line1.trim(), blankToNull(line2), city.trim(),
                blankToNull(district), blankToNull(postalCode),
                country == null ? "LK" : country.toUpperCase(Locale.ROOT));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
