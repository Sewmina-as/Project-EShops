package backend.repository.jdbc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Housekeeping for the database (PostgreSQL mode only): removes refresh tokens that expired more than a day ago and
 * idempotency keys older than two days. Runs hourly by default ({@code app.maintenance.interval-millis}). Both tables
 * would otherwise grow forever. Safe to run on several instances at once (plain DELETEs by age).
 */
@Component
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class MaintenanceJob {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceJob.class);

    private final JdbcClient jdbc;
    private final Clock clock;

    public MaintenanceJob(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.maintenance.interval-millis:3600000}",
            initialDelayString = "${app.maintenance.interval-millis:3600000}")
    public void purge() {
        try {
            Instant now = clock.instant();
            int tokens = jdbc.sql("DELETE FROM refresh_tokens WHERE expires_at < :cutoff")
                    .param("cutoff", Sql.ts(now.minus(Duration.ofDays(1)))).update();
            int keys = jdbc.sql("DELETE FROM idempotency_keys WHERE created_at < :cutoff")
                    .param("cutoff", Sql.ts(now.minus(Duration.ofDays(2)))).update();
            if (tokens > 0 || keys > 0) {
                log.info("Maintenance: removed {} expired refresh token(s) and {} old idempotency key(s)", tokens, keys);
            }
        } catch (RuntimeException e) {
            log.error("Database maintenance job failed", e); // keep the schedule alive
        }
    }
}
