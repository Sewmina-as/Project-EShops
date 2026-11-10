package backend.dto;

import java.util.Map;

/**
 * What the frontend needs to send the customer to PayHere: create a form with {@code method},
 * {@code action = checkoutUrl}, one hidden input per entry of {@code fields}, and submit it.
 * The {@code hash} field is generated on the server (the merchant secret never leaves it).
 *
 * @param checkoutUrl PayHere checkout page (sandbox or live)
 * @param method      always "POST"
 * @param fields      form fields in the order PayHere documents them
 */
public record PaymentCheckoutResponse(String checkoutUrl, String method, Map<String, String> fields) {
}
