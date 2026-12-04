package backend.service;

import backend.config.AppProperties;
import backend.dto.PageResponse;
import backend.dto.SubscriberResponse;
import backend.exception.BadRequestException;
import backend.model.NewsletterSubscriber;
import backend.model.SubscriberStatus;
import backend.repository.NewsletterRepository;
import backend.repository.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Newsletter subscriptions with double opt-in.
 *
 * <ol>
 *   <li>{@link #subscribe}: stores the address as PENDING and emails a confirmation link (valid 48 hours).</li>
 *   <li>{@link #confirm}: the link's token turns it into CONFIRMED and a welcome email carries the unsubscribe link.</li>
 *   <li>{@link #unsubscribe}: the unsubscribe token opts the address out.</li>
 * </ol>
 * Privacy: sign-up always looks the same to the caller whether or not the address was already known, nobody
 * receives newsletters without confirming, and tokens are stored only as hashes. Links point to the storefront,
 * which calls the API with POST (so mail scanners that open links cannot confirm or unsubscribe anyone).
 */
@Service
public class NewsletterService {

    private static final Duration CONFIRM_TTL = Duration.ofHours(48);

    private final NewsletterRepository subscribers;
    private final EmailSender email;
    private final String frontendBaseUrl;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public NewsletterService(NewsletterRepository subscribers, EmailSender email, AppProperties props, Clock clock) {
        this.subscribers = subscribers;
        this.email = email;
        this.frontendBaseUrl = props.frontend().baseUrl().replaceAll("/+$", "");
        this.clock = clock;
    }

    /** Starts (or restarts) a subscription. Already confirmed addresses get no email. */
    @Transactional
    public void subscribe(String rawEmail) {
        String address = UserService.normalizeEmail(rawEmail);
        Instant now = clock.instant();
        Optional<NewsletterSubscriber> existing = subscribers.findByEmail(address);
        if (existing.isPresent() && existing.get().status() == SubscriberStatus.CONFIRMED) {
            return;
        }
        String token = newToken();
        Instant expires = now.plus(CONFIRM_TTL);
        NewsletterSubscriber updated = existing.map(e -> e.awaitingConfirmation(hash(token), expires))
                .orElseGet(() -> NewsletterSubscriber.pending(address, hash(token), expires, now));
        subscribers.save(updated);

        email.send(address, "Confirm your Kadevia newsletter subscription",
                "Hi,\n\nPlease confirm your subscription to the Kadevia newsletter:\n"
                        + frontendBaseUrl + "/newsletter/confirm?token=" + token + "\n\n"
                        + "The link is valid for 48 hours. If you did not ask for this, you can ignore this email.");
    }

    /** @throws BadRequestException if the token is unknown, expired or already used */
    @Transactional
    public void confirm(String token) {
        Instant now = clock.instant();
        NewsletterSubscriber pending = subscribers.findByConfirmTokenHash(hash(token))
                .filter(s -> s.status() == SubscriberStatus.PENDING && s.confirmTokenExpiresAt() != null
                        && now.isBefore(s.confirmTokenExpiresAt()))
                .orElseThrow(() -> new BadRequestException(
                        "This confirmation link is invalid, expired or already used."));

        String unsubscribeToken = newToken();
        subscribers.save(pending.confirmed(hash(unsubscribeToken), now));

        email.send(pending.email(), "Welcome to the Kadevia newsletter",
                "Thanks for subscribing!\n\nYou can unsubscribe at any time:\n"
                        + frontendBaseUrl + "/newsletter/unsubscribe?token=" + unsubscribeToken);
    }

    /** Opts an address out. Idempotent for a known token. @throws BadRequestException if the token is unknown */
    public void unsubscribe(String token) {
        NewsletterSubscriber subscriber = subscribers.findByUnsubscribeTokenHash(hash(token))
                .orElseThrow(() -> new BadRequestException("This unsubscribe link is invalid."));
        if (subscriber.status() == SubscriberStatus.CONFIRMED) {
            subscribers.save(subscriber.unsubscribed(clock.instant()));
        }
    }

    public PageResponse<SubscriberResponse> list(SubscriberStatus status, int page, int size) {
        PageResult<NewsletterSubscriber> result = subscribers.search(status, page, size);
        return PageResponse.of(result.items().stream().map(SubscriberResponse::from).toList(), page, size,
                result.totalItems());
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
