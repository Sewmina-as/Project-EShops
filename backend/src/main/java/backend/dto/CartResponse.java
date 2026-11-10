package backend.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * The cart with current prices and a price preview.
 *
 * <p>Only lines without an {@code issue} count towards the amounts. If {@code hasIssues} is true the
 * customer must fix the cart (reduce quantity or remove the item) before checkout can succeed.
 *
 * @param itemCount   total units across all lines
 * @param subtotal    sum of line totals of available lines
 * @param shippingFee shipping that would be charged now
 * @param total       subtotal + shipping
 * @param hasIssues   true if any line is unavailable or exceeds stock
 */
public record CartResponse(
        List<Item> items,
        int itemCount,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal total,
        String currency,
        boolean hasIssues) {

    /**
     * One cart line.
     *
     * @param available      true if the product is active and enough units are in stock
     * @param availableStock units that can currently be bought (0 if unavailable)
     * @param issue          null, or UNAVAILABLE / OUT_OF_STOCK / INSUFFICIENT_STOCK
     */
    public record Item(
            Long productId,
            String name,
            String imageUrl,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal,
            boolean available,
            int availableStock,
            String issue) {
    }
}
