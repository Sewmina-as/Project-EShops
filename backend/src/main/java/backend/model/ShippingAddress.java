package backend.model;

/** Delivery address copied into the order so later profile changes never alter past orders. */
public record ShippingAddress(
        String fullName,
        String phone,
        String line1,
        String line2,
        String city,
        String district,
        String postalCode,
        String country) {
}
