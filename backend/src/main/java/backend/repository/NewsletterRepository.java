package backend.repository;

import backend.model.NewsletterSubscriber;
import backend.model.SubscriberStatus;

import java.util.Optional;

/** Storage abstraction for newsletter subscribers (email is the unique key). */
public interface NewsletterRepository {

    Optional<NewsletterSubscriber> findByEmail(String email);

    Optional<NewsletterSubscriber> findByConfirmTokenHash(String hash);

    Optional<NewsletterSubscriber> findByUnsubscribeTokenHash(String hash);

    /** Inserts or replaces the subscriber (matched by email). */
    void save(NewsletterSubscriber subscriber);

    /** Subscribers (admin), newest first, optionally restricted to one status. */
    PageResult<NewsletterSubscriber> search(SubscriberStatus status, int page, int size);
}
