package backend.dto;

import backend.model.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Moves one shipment forward. Allowed targets: PROCESSING, SHIPPED, DELIVERED, CANCELLED (confirmation of
 * payment is never done here). {@code trackingNumber} is stored with the shipment.
 */
public record ShipmentStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 200) String note,
        @Size(max = 60) @Pattern(regexp = "^[A-Za-z0-9 -]*$", message = "may contain letters, digits, spaces and dashes") String trackingNumber) {
}
