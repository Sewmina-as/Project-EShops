package backend.model;

import java.time.Instant;
import java.util.UUID;

/**
 * One entry of an order's audit trail.
 *
 * @param status    the status entered
 * @param at        when
 * @param note      optional reason
 * @param changedBy user who caused it; null when the system did (e.g. automatic expiry)
 */
public record StatusChange(OrderStatus status, Instant at, String note, UUID changedBy) {
}
