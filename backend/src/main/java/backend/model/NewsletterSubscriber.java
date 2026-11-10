package backend.model;

import java.time.Instant;

/**
 * A newsletter subscriber. Confirmation and unsubscribe tokens are stored only as SHA-256 hashes,
 * so a leaked data store cannot be used to confirm or cancel anyone's subscription.
 *
 * @param email                 normalised (trimmed, lower-case) address; unique
 * @param status                subscription state
 * @param confirmTokenHash      hash of the pending confirmation token, null once used
 * @param confirmTokenExpiresAt expiry of the confirmation token
 * @param unsubscribeTokenHash  hash of the unsubscribe token (issued at confirmation)
 * @param createdAt             first sign-up time
 * @param confirmedAt           confirmation time
 * @param unsubscribedAt        opt-out time
 */
public record NewsletterSubscriber(
        String email,
        SubscriberStatus status,
        String confirmTokenHash,
        Instant confirmTokenExpiresAt,
        String unsubscribeTokenHash,
        Instant createdAt,
        Instant confirmedAt,
        Instant unsubscribedAt) {

    /** @return a new pending subscriber awaiting confirmation */
    public static NewsletterSubscriber pending(String email, String confirmHash, Instant expires, Instant now) {
        return new NewsletterSubscriber(email, SubscriberStatus.PENDING, confirmHash, expires, null, now, null, null);
    }

    /** @return this subscriber with a fresh confirmation token (re-sent link, or re-subscribe after opting out) */
    public NewsletterSubscriber awaitingConfirmation(String confirmHash, Instant expires) {
        return new NewsletterSubscriber(email, SubscriberStatus.PENDING, confirmHash, expires, unsubscribeTokenHash,
                createdAt, confirmedAt, unsubscribedAt);
    }

    /** @return this subscriber confirmed, with the confirmation token consumed */
    public NewsletterSubscriber confirmed(String unsubscribeHash, Instant now) {
        return new NewsletterSubscriber(email, SubscriberStatus.CONFIRMED, null, null, unsubscribeHash, createdAt,
                now, null);
    }

    /** @return this subscriber opted out */
    public NewsletterSubscriber unsubscribed(Instant now) {
        return new NewsletterSubscriber(email, SubscriberStatus.UNSUBSCRIBED, null, null, unsubscribeTokenHash,
                createdAt, confirmedAt, now);
    }
}
