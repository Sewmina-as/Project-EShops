package backend.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A purchased line, frozen at order time (name, image, price and seller are copied from the product).
 * Later catalog edits therefore never change what the customer was charged.
 *
 * @param storeId the selling store at order time, or null for the platform; decides which shipment the item belongs to
 */
public record OrderItem(Long productId, String name, String imageUrl, BigDecimal unitPrice, int quantity,
                        BigDecimal lineTotal, UUID storeId) {
}
