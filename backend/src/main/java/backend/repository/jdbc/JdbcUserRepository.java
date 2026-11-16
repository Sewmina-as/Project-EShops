package backend.repository.jdbc;

import backend.model.Role;
import backend.model.User;
import backend.repository.UserRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link UserRepository}.
 *
 * <p>{@link #save} writes only the login-related state; password, roles and token version are changed through their
 * own single-column statements, so concurrent changes to different parts of a user cannot overwrite each other.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcUserRepository implements UserRepository {

    private static final String COLUMNS =
            "id, email, full_name, password_hash, enabled, failed_login_attempts, locked_until, token_version, created_at";

    /** A users row before its roles are attached. */
    private record Row(UUID id, String email, String fullName, String passwordHash, boolean enabled, int failed,
                       Instant lockedUntil, int tokenVersion, Instant createdAt) {

        User toUser(Set<Role> roles) {
            return User.restore(id, email, fullName, passwordHash, roles, createdAt, enabled, failed, lockedUntil,
                    tokenVersion);
        }
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcUserRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM users WHERE id = :id").param("id", id)
                .query((rs, i) -> row(rs)).optional().map(r -> r.toUser(rolesOf(r.id())));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM users WHERE email = :email").param("email", email)
                .query((rs, i) -> row(rs)).optional().map(r -> r.toUser(rolesOf(r.id())));
    }

    @Override
    public List<User> findAll() {
        List<Row> rows = jdbc.sql("SELECT " + COLUMNS + " FROM users ORDER BY created_at, id")
                .query((rs, i) -> row(rs)).list();
        Map<UUID, Set<Role>> roles = new HashMap<>();
        jdbc.sql("SELECT user_id, role FROM user_roles").query((rs, i) -> {
            roles.computeIfAbsent(Sql.uuid(rs, "user_id"), k -> EnumSet.noneOf(Role.class))
                    .add(Role.valueOf(rs.getString("role")));
            return 0;
        }).list();
        return rows.stream().map(r -> r.toUser(roles.getOrDefault(r.id(), EnumSet.noneOf(Role.class)))).toList();
    }

    @Override
    public boolean addIfEmailAbsent(User user) {
        Boolean inserted = tx.execute(status -> {
            int rows = jdbc.sql("INSERT INTO users (" + COLUMNS + ") VALUES (:id, :email, :name, :hash, :enabled, 0, "
                            + "NULL, :tv, :created) ON CONFLICT (email) DO NOTHING")
                    .param("id", user.getId()).param("email", user.getEmail()).param("name", user.getFullName())
                    .param("hash", user.getPasswordHash()).param("enabled", user.isEnabled())
                    .param("tv", user.getTokenVersion()).param("created", Sql.ts(user.getCreatedAt())).update();
            if (rows == 0) {
                return false;
            }
            insertRoles(user.getId(), user.getRoles());
            return true;
        });
        return Boolean.TRUE.equals(inserted);
    }

    @Override
    public void save(User user) {
        jdbc.sql("UPDATE users SET enabled = :enabled, failed_login_attempts = :failed, locked_until = :locked "
                        + "WHERE id = :id")
                .param("enabled", user.isEnabled()).param("failed", user.getFailedLoginAttempts())
                .param("locked", Sql.ts(user.getLockedUntil())).param("id", user.getId()).update();
    }

    @Override
    public void updatePassword(UUID userId, String passwordHash) {
        jdbc.sql("UPDATE users SET password_hash = :hash WHERE id = :id")
                .param("hash", passwordHash).param("id", userId).update();
    }

    @Override
    public void updateRoles(UUID userId, Set<Role> roles) {
        tx.executeWithoutResult(status -> {
            jdbc.sql("DELETE FROM user_roles WHERE user_id = :id").param("id", userId).update();
            insertRoles(userId, roles);
        });
    }

    @Override
    public void incrementTokenVersion(UUID userId) {
        jdbc.sql("UPDATE users SET token_version = token_version + 1 WHERE id = :id").param("id", userId).update();
    }

    private void insertRoles(UUID userId, Set<Role> roles) {
        for (Role role : roles) {
            jdbc.sql("INSERT INTO user_roles (user_id, role) VALUES (:id, :role)")
                    .param("id", userId).param("role", role.name()).update();
        }
    }

    private Set<Role> rolesOf(UUID userId) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        jdbc.sql("SELECT role FROM user_roles WHERE user_id = :id").param("id", userId)
                .query(String.class).list().forEach(name -> roles.add(Role.valueOf(name)));
        return roles;
    }

    private static Row row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Row(Sql.uuid(rs, "id"), rs.getString("email"), rs.getString("full_name"),
                rs.getString("password_hash"), rs.getBoolean("enabled"), rs.getInt("failed_login_attempts"),
                Sql.instant(rs, "locked_until"), rs.getInt("token_version"), Sql.instant(rs, "created_at"));
    }
}
