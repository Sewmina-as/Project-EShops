package backend.config;

import org.springframework.jdbc.datasource.AbstractDataSource;

import java.sql.Connection;

/**
 * Stand-in DataSource for the default in-memory mode. It exists only so Spring Boot does not try to build a real
 * connection pool without a database URL; any attempt to use it fails loudly, which would mean a SQL repository
 * was wired while {@code app.persistence=memory}.
 */
final class NoDatabaseDataSource extends AbstractDataSource {

    private static final String MESSAGE =
            "No database is configured: app.persistence=memory. Activate the 'postgres' profile to use PostgreSQL.";

    @Override
    public Connection getConnection() {
        throw new UnsupportedOperationException(MESSAGE);
    }

    @Override
    public Connection getConnection(String username, String password) {
        throw new UnsupportedOperationException(MESSAGE);
    }
}
