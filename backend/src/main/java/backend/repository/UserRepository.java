package backend.repository;

import backend.model.User;

import backend.model.Role;

import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage abstraction for users. Backed by {@link InMemoryUserRepository} until the database
 * is connected; the JPA version must enforce a UNIQUE constraint on email.
 */
public interface UserRepository {

    Optional<User> findById(UUID id);

    /** @param email already-normalised email */
    Optional<User> findByEmail(String email);

    List<User> findAll();

    /**
     * Atomically inserts a new user unless the email is taken (maps to INSERT with a unique constraint).
     *
     * @return true if inserted, false if the email already exists
     */
    boolean addIfEmailAbsent(User user);

    /**
     * Persists the login-related state of an existing user: enabled flag, failed-login counter and lock time.
     * Password, roles and token version have their own methods below, so a login that finishes while a password
     * change is happening can never overwrite the new password.
     */
    void save(User user);

    /** Atomically replaces the password hash. */
    void updatePassword(UUID userId, String passwordHash);

    /** Atomically replaces the user's roles. */
    void updateRoles(UUID userId, Set<Role> roles);

    /** Atomically increments the token version, invalidating all access tokens issued so far. */
    void incrementTokenVersion(UUID userId);
}
