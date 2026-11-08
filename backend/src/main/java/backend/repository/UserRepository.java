package backend.repository;

import backend.model.User;

import java.util.List;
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

    /** Persists changes to an existing user (e.g. lockout counters). */
    void save(User user);
}
