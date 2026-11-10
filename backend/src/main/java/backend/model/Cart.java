package backend.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A signed-in user's shopping cart (one per user). Immutable; every change produces a new instance
 * so the repository can swap it atomically.
 *
 * @param userId    owner
 * @param lines     cart lines in the order they were added
 * @param updatedAt last change time
 */
public record Cart(UUID userId, List<CartLine> lines, Instant updatedAt) {

    public Cart {
        lines = List.copyOf(lines);
    }

    /** @return an empty cart for the user */
    public static Cart empty(UUID userId) {
        return new Cart(userId, List.of(), Instant.EPOCH);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** @return quantity of the product in the cart, 0 if absent */
    public int quantityOf(Long productId) {
        return lines.stream().filter(l -> l.productId().equals(productId)).mapToInt(CartLine::quantity).sum();
    }

    /** @return a copy where the product's line has the given quantity (appended if new) */
    public Cart withLine(Long productId, int quantity, Instant now) {
        List<CartLine> updated = new ArrayList<>();
        boolean replaced = false;
        for (CartLine line : lines) {
            if (line.productId().equals(productId)) {
                updated.add(new CartLine(productId, quantity));
                replaced = true;
            } else {
                updated.add(line);
            }
        }
        if (!replaced) {
            updated.add(new CartLine(productId, quantity));
        }
        return new Cart(userId, updated, now);
    }

    /** @return a copy without the product's line */
    public Cart without(Long productId, Instant now) {
        return new Cart(userId, lines.stream().filter(l -> !l.productId().equals(productId)).toList(), now);
    }
}
