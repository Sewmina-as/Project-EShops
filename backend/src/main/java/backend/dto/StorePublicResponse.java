package backend.dto;

import backend.model.Store;

import java.time.Instant;

/** What shoppers see about a store. */
public record StorePublicResponse(String slug, String name, String description, Instant since) {

    public static StorePublicResponse from(Store s) {
        return new StorePublicResponse(s.slug(), s.name(), s.description(), s.createdAt());
    }
}
