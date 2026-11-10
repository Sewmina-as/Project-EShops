package backend.dto;

import backend.model.NewsletterSubscriber;
import backend.model.SubscriberStatus;

import java.time.Instant;

/** Admin view of a subscriber (never includes tokens or hashes). */
public record SubscriberResponse(String email, SubscriberStatus status, Instant createdAt, Instant confirmedAt,
                                 Instant unsubscribedAt) {

    public static SubscriberResponse from(NewsletterSubscriber s) {
        return new SubscriberResponse(s.email(), s.status(), s.createdAt(), s.confirmedAt(), s.unsubscribedAt());
    }
}
