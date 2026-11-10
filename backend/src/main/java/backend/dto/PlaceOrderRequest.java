package backend.dto;

import backend.model.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Checkout payload. The items come from the server-side cart, never from the request, so a client
 * cannot choose its own prices or quantities.
 */
public record PlaceOrderRequest(
        @NotNull @Valid ShippingAddressRequest shippingAddress,
        @NotNull PaymentMethod paymentMethod,
        @Size(max = 500) String note) {
}
