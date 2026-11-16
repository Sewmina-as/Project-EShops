package backend.repository;

import backend.model.NewsletterSubscriber;
import backend.model.SubscriberStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Temporary in-memory subscriber store (lost on restart). */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryNewsletterRepository implements NewsletterRepository {

    private final Map<String, NewsletterSubscriber> byEmail = new ConcurrentHashMap<>();

    @Override
    public Optional<NewsletterSubscriber> findByEmail(String email) {
        return Optional.ofNullable(byEmail.get(email));
    }

    @Override
    public Optional<NewsletterSubscriber> findByConfirmTokenHash(String hash) {
        return byEmail.values().stream().filter(s -> hash.equals(s.confirmTokenHash())).findFirst();
    }

    @Override
    public Optional<NewsletterSubscriber> findByUnsubscribeTokenHash(String hash) {
        return byEmail.values().stream().filter(s -> hash.equals(s.unsubscribeTokenHash())).findFirst();
    }

    @Override
    public void save(NewsletterSubscriber subscriber) {
        byEmail.put(subscriber.email(), subscriber);
    }

    @Override
    public PageResult<NewsletterSubscriber> search(SubscriberStatus status, int page, int size) {
        return PageResult.slice(byEmail.values().stream()
                .filter(s -> status == null || s.status() == status)
                .sorted(Comparator.comparing(NewsletterSubscriber::createdAt).thenComparing(NewsletterSubscriber::email)
                        .reversed())
                .toList(), page, size);
    }
}
