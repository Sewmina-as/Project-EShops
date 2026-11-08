package backend.dto;

import backend.model.Product;

import java.math.BigDecimal;

/**
 * Public API representation of a {@link Product}.
 *
 * <p>Kept separate from the domain model so the API contract can evolve (add/rename
 * fields, hide internal ones) without touching business code. JSON field names are the
 * same as the original endpoint, so the existing frontend keeps working.
 */
public record ProductResponse(
        Long id,
        String name,
        BigDecimal price,
        String imageUrl,
        String category,
        Double rating) {

    /** Maps a domain product to its API representation. */
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.id(), p.name(), p.price(), p.imageUrl(), p.category(), p.rating());
    }
}
