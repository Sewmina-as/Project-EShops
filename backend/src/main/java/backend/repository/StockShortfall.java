package backend.repository;

/**
 * Why a stock reservation failed for one product.
 *
 * @param productId product id
 * @param requested units asked for
 * @param available units that can actually be reserved (0 if the product is inactive or unknown)
 */
public record StockShortfall(Long productId, int requested, int available) {
}
