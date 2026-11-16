package backend.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * An account that can sign in.
 *
 * <p>Holds only a password <em>hash</em> (never the password). Failed-login counters and the
 * lock timestamp live here so the lockout rule is enforced in one place. Mutating methods are
 * synchronized because the in-memory repository hands out shared instances; once a database
 * is used, a JPA entity with an optimistic-lock {@code @Version} replaces this mechanism.
 */
public final class User {

    private final UUID id;
    private final String email;
    private final String fullName;
    private volatile Set<Role> roles;
    private final Instant createdAt;

    private String passwordHash;
    private volatile int tokenVersion;
    private boolean enabled = true;
    private int failedLoginAttempts;
    private Instant lockedUntil;

    public User(UUID id, String email, String fullName, String passwordHash, Set<Role> roles, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.roles = Collections.unmodifiableSet(EnumSet.copyOf(roles));
        this.createdAt = createdAt;
    }

    /**
     * Rebuilds a user from stored data (used by SQL repositories).
     */
    public static User restore(UUID id, String email, String fullName, String passwordHash, Set<Role> roles,
                               Instant createdAt, boolean enabled, int failedLoginAttempts, Instant lockedUntil,
                               int tokenVersion) {
        User user = new User(id, email, fullName, passwordHash, roles, createdAt);
        user.enabled = enabled;
        user.failedLoginAttempts = failedLoginAttempts;
        user.lockedUntil = lockedUntil;
        user.tokenVersion = tokenVersion;
        return user;
    }

    /** @return consecutive failed logins since the last success or lock expiry */
    public synchronized int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    /** @return when the temporary lockout ends, or null */
    public synchronized Instant getLockedUntil() {
        return lockedUntil;
    }

    public UUID getId() {
        return id;
    }

    /** Normalised (trimmed, lower-case) email; unique across users. */
    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public synchronized String getPasswordHash() {
        return passwordHash;
    }

    /** Replaces the stored hash (password change). Callers must also revoke the user's refresh tokens. */
    public synchronized void setPasswordHash(String newHash) {
        this.passwordHash = newHash;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    /** @return the version stamped into access tokens; tokens carrying an older version are rejected */
    public int getTokenVersion() {
        return tokenVersion;
    }

    /** Invalidates every access token issued so far (password change, store suspension). */
    public synchronized void bumpTokenVersion() {
        tokenVersion++;
    }

    /** Grants a role. It reaches access tokens issued after the user's next login or token refresh. */
    public synchronized void addRole(Role role) {
        EnumSet<Role> updated = EnumSet.noneOf(Role.class);
        updated.addAll(roles);
        updated.add(role);
        roles = Collections.unmodifiableSet(updated);
    }

    /** Removes a role. */
    public synchronized void removeRole(Role role) {
        EnumSet<Role> updated = EnumSet.noneOf(Role.class);
        updated.addAll(roles);
        updated.remove(role);
        roles = Collections.unmodifiableSet(updated);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public synchronized boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** @return true while the temporary lockout is still in force at {@code now} */
    public synchronized boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * Records a failed login. When {@code maxAttempts} consecutive failures are reached the
     * account is locked for {@code lockDuration}.
     *
     * @return true if this failure caused the account to become locked
     */
    public synchronized boolean registerFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            // Previous lock has expired: start counting afresh.
            lockedUntil = null;
            failedLoginAttempts = 0;
        }
        failedLoginAttempts++;
        if (failedLoginAttempts >= maxAttempts) {
            lockedUntil = now.plus(lockDuration);
            failedLoginAttempts = 0;
            return true;
        }
        return false;
    }

    /** Clears the failure counter and any lock after a successful login. */
    public synchronized void resetFailedLogins() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }
}
