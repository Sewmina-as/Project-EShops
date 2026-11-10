package backend.repository;

import backend.model.Cart;

import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Storage abstraction for carts (one per user). All changes go through {@link #update} so
 * concurrent requests from the same user (two tabs) cannot lose each other's changes.
 */
public interface CartRepository {

    /** @return the user's cart, or an empty cart if none exists */
    Cart get(UUID userId);

    /**
     * Atomically applies a change to the user's cart. If {@code change} throws, nothing is stored.
     * SQL equivalent: load the cart row {@code FOR UPDATE}, apply, save, commit.
     *
     * @return the stored result
     */
    Cart update(UUID userId, UnaryOperator<Cart> change);
}
