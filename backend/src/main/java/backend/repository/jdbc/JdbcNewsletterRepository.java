package backend.repository.jdbc;

import backend.model.NewsletterSubscriber;
import backend.model.SubscriberStatus;
import backend.repository.NewsletterRepository;
import backend.repository.PageResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** PostgreSQL implementation of {@link NewsletterRepository}; the email is the primary key. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcNewsletterRepository implements NewsletterRepository {

    private static final String COLUMNS = "email, status, confirm_token_hash, confirm_token_expires_at, "
            + "unsubscribe_token_hash, created_at, confirmed_at, unsubscribed_at";

    private static final RowMapper<NewsletterSubscriber> MAPPER = (rs, i) -> new NewsletterSubscriber(
            rs.getString("email"), SubscriberStatus.valueOf(rs.getString("status")),
            rs.getString("confirm_token_hash"), Sql.instant(rs, "confirm_token_expires_at"),
            rs.getString("unsubscribe_token_hash"), Sql.instant(rs, "created_at"), Sql.instant(rs, "confirmed_at"),
            Sql.instant(rs, "unsubscribed_at"));

    private final JdbcClient jdbc;

    public JdbcNewsletterRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<NewsletterSubscriber> findByEmail(String email) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM newsletter_subscribers WHERE email = :e").param("e", email)
                .query(MAPPER).optional();
    }

    @Override
    public Optional<NewsletterSubscriber> findByConfirmTokenHash(String hash) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM newsletter_subscribers WHERE confirm_token_hash = :h")
                .param("h", hash).query(MAPPER).optional();
    }

    @Override
    public Optional<NewsletterSubscriber> findByUnsubscribeTokenHash(String hash) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM newsletter_subscribers WHERE unsubscribe_token_hash = :h")
                .param("h", hash).query(MAPPER).optional();
    }

    @Override
    public void save(NewsletterSubscriber s) {
        jdbc.sql("INSERT INTO newsletter_subscribers (" + COLUMNS + ") VALUES (:email, :status, :confirmHash, "
                        + ":confirmExpires, :unsubHash, :created, :confirmed, :unsubscribed) "
                        + "ON CONFLICT (email) DO UPDATE SET status = EXCLUDED.status, "
                        + "confirm_token_hash = EXCLUDED.confirm_token_hash, "
                        + "confirm_token_expires_at = EXCLUDED.confirm_token_expires_at, "
                        + "unsubscribe_token_hash = EXCLUDED.unsubscribe_token_hash, "
                        + "confirmed_at = EXCLUDED.confirmed_at, unsubscribed_at = EXCLUDED.unsubscribed_at")
                .param("email", s.email()).param("status", s.status().name())
                .param("confirmHash", s.confirmTokenHash()).param("confirmExpires", Sql.ts(s.confirmTokenExpiresAt()))
                .param("unsubHash", s.unsubscribeTokenHash()).param("created", Sql.ts(s.createdAt()))
                .param("confirmed", Sql.ts(s.confirmedAt())).param("unsubscribed", Sql.ts(s.unsubscribedAt()))
                .update();
    }

    @Override
    public PageResult<NewsletterSubscriber> search(SubscriberStatus status, int page, int size) {
        String where = status == null ? "" : " WHERE status = :status";
        JdbcClient.StatementSpec count = jdbc.sql("SELECT count(*) FROM newsletter_subscribers" + where);
        JdbcClient.StatementSpec rows = jdbc.sql("SELECT " + COLUMNS + " FROM newsletter_subscribers" + where
                + " ORDER BY created_at DESC, email DESC LIMIT :limit OFFSET :offset");
        if (status != null) {
            count = count.param("status", status.name());
            rows = rows.param("status", status.name());
        }
        long total = count.query(Long.class).single();
        List<NewsletterSubscriber> items = rows.param("limit", size).param("offset", (long) page * size)
                .query(MAPPER).list();
        return new PageResult<>(items, total);
    }
}
