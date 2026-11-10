package backend.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A vendor's shop on the platform. One store per owner. Products point to their store by id; a product
 * without a store belongs to the platform itself ("ShopKart") and is fulfilled by administrators.
 *
 * @param id          unique id
 * @param slug        URL-safe unique name derived from the store name; never changes
 * @param name        display name
 * @param description public description, may be null
 * @param ownerUserId the vendor user
 * @param status      approval state
 * @param createdAt   application time
 * @param updatedAt   last change
 */
public record Store(
        UUID id,
        String slug,
        String name,
        String description,
        UUID ownerUserId,
        StoreStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public Store withId(UUID newId) {
        return new Store(newId, slug, name, description, ownerUserId, status, createdAt, updatedAt);
    }

    public Store withStatus(StoreStatus newStatus, Instant now) {
        return new Store(id, slug, name, description, ownerUserId, newStatus, createdAt, now);
    }

    public Store withDetails(String newName, String newDescription, StoreStatus newStatus, Instant now) {
        return new Store(id, slug, newName, newDescription, ownerUserId, newStatus, createdAt, now);
    }
}
