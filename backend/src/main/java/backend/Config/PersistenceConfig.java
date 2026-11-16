package backend.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * Wiring that only applies to the default in-memory mode ({@code app.persistence=memory}).
 *
 * <p>With the PostgreSQL profile Spring Boot builds the connection pool, runs the Flyway migrations and provides the
 * transaction manager itself; here we provide harmless stand-ins so the same application code and the same JDBC
 * starters work without a database.
 */
@Configuration
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class PersistenceConfig {

    @Bean
    public DataSource inMemoryModeDataSource() {
        return new NoDatabaseDataSource();
    }

    @Bean
    public PlatformTransactionManager inMemoryModeTransactionManager() {
        return new NoOpTransactionManager();
    }
}
