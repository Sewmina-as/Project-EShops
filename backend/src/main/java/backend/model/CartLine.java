package backend.model;

/**
 * One line of a cart: a product and how many units. Prices are not stored; they are read from
 * the catalog each time so the cart always shows current prices.
 */
public record CartLine(Long productId, int quantity) {
}
