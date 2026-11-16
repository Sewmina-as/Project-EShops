package backend.repository;

import backend.model.User;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary in-memory user store (data is lost on restart). Replace with a JPA implementation
 * when PostgreSQL is connected.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryUserRepository implements UserRepository {

    private final Map<UUID, User> byId = new ConcurrentHashMap<>();
    private final Map<String, UUID> idByEmail = new ConcurrentHashMap<>();

    @Override
    public Optional<User> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        UUID id = idByEmail.get(email);
        return id == null ? Optional.empty() : findById(id);
    }

    @Override
    public List<User> findAll() {
        return byId.values().stream().sorted(Comparator.comparing(User::getCreatedAt)).toList();
    }

    @Override
    public boolean addIfEmailAbsent(User user) {
        if (idByEmail.putIfAbsent(user.getEmail(), user.getId()) != null) {
            return false;
        }
        byId.put(user.getId(), user);
        return true;
    }

    @Override
    public void save(User user) {
        byId.put(user.getId(), user);
    }

    // The in-memory store hands out the same User instance to everybody, so the caller's change is already visible.

    @Override
    public void updatePassword(UUID userId, String passwordHash) {
        // already applied to the shared instance
    }

    @Override
    public void updateRoles(UUID userId, java.util.Set<backend.model.Role> roles) {
        // already applied to the shared instance
    }

    @Override
    public void incrementTokenVersion(UUID userId) {
        // already applied to the shared instance
    }
}
