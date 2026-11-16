package backend.repository;

import backend.model.Store;
import backend.model.StoreStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Temporary in-memory store repository (lost on restart). Mutations are synchronized to keep uniqueness rules intact. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryStoreRepository implements StoreRepository {

    private final Map<UUID, Store> byId = new HashMap<>();

    @Override
    public synchronized Optional<Store> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized Optional<Store> findBySlug(String slug) {
        return byId.values().stream().filter(s -> s.slug().equals(slug)).findFirst();
    }

    @Override
    public synchronized Optional<Store> findByOwner(UUID ownerUserId) {
        return byId.values().stream().filter(s -> s.ownerUserId().equals(ownerUserId)).findFirst();
    }

    @Override
    public synchronized List<Store> findAll() {
        return new ArrayList<>(byId.values());
    }

    @Override
    public synchronized InsertResult insert(Store store) {
        if (byId.values().stream().anyMatch(s -> s.ownerUserId().equals(store.ownerUserId()))) {
            return new InsertResult(InsertStatus.OWNER_HAS_STORE, null);
        }
        if (byId.values().stream().anyMatch(s -> s.slug().equals(store.slug()))) {
            return new InsertResult(InsertStatus.SLUG_TAKEN, null);
        }
        Store stored = store.id() == null ? store.withId(UUID.randomUUID()) : store;
        byId.put(stored.id(), stored);
        return new InsertResult(InsertStatus.INSERTED, stored);
    }

    @Override
    public synchronized void update(Store store) {
        byId.replace(store.id(), store);
    }

    @Override
    public synchronized PageResult<Store> search(StoreStatus status, int page, int size) {
        return PageResult.slice(byId.values().stream()
                .filter(s -> status == null || s.status() == status)
                .sorted(Comparator.comparing(Store::createdAt).thenComparing(Store::id).reversed())
                .toList(), page, size);
    }
}
