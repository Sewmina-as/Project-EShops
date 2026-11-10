package backend.dto;

import backend.model.Payment;
import backend.model.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** API view of a payment attempt. */
public record PaymentResponse(
        UUID id,
        UUID orderId,
        PaymentStatus status,
        BigDecimal amount,
        String currency,
        String gatewayPaymentId,
        String note,
        Instant createdAt,
        Instant updatedAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.id(), p.orderId(), p.status(), p.amount(), p.currency(), p.gatewayPaymentId(),
                p.note(), p.createdAt(), p.updatedAt());
    }
}
