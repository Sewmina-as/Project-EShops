package backend.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One payment attempt for an order. An order can have several attempts (failed, then retried).
 *
 * @param id               unique id
 * @param orderId          the order being paid
 * @param userId           the paying customer
 * @param amount           amount requested (equals the order total)
 * @param currency         ISO-4217 code
 * @param status           current state
 * @param gatewayPaymentId PayHere's own payment id, once known
 * @param statusCode       last raw status code received from the gateway, if any
 * @param note             operational remark, e.g. "refund required"
 * @param createdAt        when the attempt started
 * @param updatedAt        last change
 */
public record Payment(
        UUID id,
        UUID orderId,
        UUID userId,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String gatewayPaymentId,
        String statusCode,
        String note,
        Instant createdAt,
        Instant updatedAt) {

    /** @return a copy with the result of a gateway notification applied */
    public Payment withResult(PaymentStatus newStatus, String newGatewayPaymentId, String newStatusCode,
                              String newNote, Instant now) {
        return new Payment(id, orderId, userId, amount, currency, newStatus,
                newGatewayPaymentId != null ? newGatewayPaymentId : gatewayPaymentId, newStatusCode,
                newNote != null ? newNote : note, createdAt, now);
    }
}
