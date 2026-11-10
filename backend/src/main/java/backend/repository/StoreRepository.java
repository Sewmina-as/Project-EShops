package backend.repository;

import backend.model.Store;
import backend.model.StoreStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Storage abstraction for stores. Slug and owner are each unique (UNIQUE constraints in SQL). */
public interface StoreRepository {

    /** Outcome of {@link #insert}. */
    enum InsertStatus { INSERTED, SLUG_TAKEN, OWNER_HAS_STORE }

    /** @param store the stored store (set only when INSERTED) */
    record InsertResult(InsertStatus status, Store store) {
    }

    Optional<Store> findById(UUID id);

    Optional<Store> findBySlug(String slug);

    Optional<Store> findByOwner(UUID ownerUserId);

    List<Store> findAll();

    /** Atomically inserts unless the slug or the owner already has a store. */
    InsertResult insert(Store store);

    /** Replaces an existing store (matched by id). */
    void update(Store store);

    /** Stores (admin), newest first, optionally restricted to one status. */
    PageResult<Store> search(StoreStatus status, int page, int size);
}
