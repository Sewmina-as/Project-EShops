package backend.dto;

import backend.model.Store;
import backend.model.StoreStatus;

import java.time.Instant;
import java.util.UUID;

/** Owner / administrator view of a store. */
public record StoreResponse(UUID id, String slug, String name, String description, StoreStatus status, UUID ownerId,
                            Instant createdAt, Instant updatedAt) {

    public static StoreResponse from(Store s) {
        return new StoreResponse(s.id(), s.slug(), s.name(), s.description(), s.status(), s.ownerUserId(),
                s.createdAt(), s.updatedAt());
    }
}
