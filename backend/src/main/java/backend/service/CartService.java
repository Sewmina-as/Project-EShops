package backend.service;

import backend.config.AppProperties;
import backend.dto.CartItemRequest;
import backend.dto.CartResponse;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Cart;
import backend.model.CartLine;
import backend.model.Product;
import backend.repository.CartRepository;
import backend.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-side shopping cart.
 *
 * <p>Rules enforced here: only active products can be added; quantity per line and number of lines are
 * capped; a line cannot exceed current stock. Stock is only <em>checked</em> for the cart (it is
 * <em>reserved</em> at checkout by {@code OrderService}). Every change is applied atomically per user.
 */
@Service
public class CartService {

    private final CartRepository carts;
    private final ProductRepository products;
    private final PricingService pricing;
    private final Clock clock;
    private final int maxLineQuantity;
    private final int maxCartLines;

    public CartService(CartRepository carts, ProductRepository products, PricingService pricing, AppProperties props,
                       Clock clock) {
        this.carts = carts;
        this.products = products;
        this.pricing = pricing;
        this.clock = clock;
        this.maxLineQuantity = props.orders().maxLineQuantity();
        this.maxCartLines = props.orders().maxCartLines();
    }

    /** The cart with current prices, availability and a price preview. */
    public CartResponse view(UUID userId) {
        Cart cart = carts.get(userId);
        List<CartResponse.Item> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int itemCount = 0;
        boolean hasIssues = false;

        for (CartLine line : cart.lines()) {
            Product p = products.findById(line.productId()).orElse(null);
            CartResponse.Item item = toItem(line, p);
            items.add(item);
            itemCount += line.quantity();
            if (item.issue() == null) {
                subtotal = subtotal.add(item.lineTotal());
            } else {
                hasIssues = true;
            }
        }
        PricingService.Totals totals = pricing.price(subtotal);
        return new CartResponse(items, itemCount, totals.subtotal(), totals.shippingFee(), totals.total(),
                pricing.currency(), hasIssues);
    }

    /** Adds units of a product (merging with an existing line). */
    public CartResponse add(UUID userId, Long productId, int quantity) {
        Product p = requireActive(productId);
        Instant now = clock.instant();
        carts.update(userId, cart -> {
            int existing = cart.quantityOf(productId);
            if (existing == 0 && cart.lines().size() >= maxCartLines) {
                throw new BadRequestException("Your cart can hold at most " + maxCartLines + " different items.");
            }
            return cart.withLine(productId, checkedQuantity(p, existing + quantity), now);
        });
        return view(userId);
    }

    /** Sets the exact quantity of an item that is already in the cart. */
    public CartResponse setQuantity(UUID userId, Long productId, int quantity) {
        Product p = requireActive(productId);
        Instant now = clock.instant();
        carts.update(userId, cart -> {
            if (cart.quantityOf(productId) == 0) {
                throw new ResourceNotFoundException("Cart item", productId);
            }
            return cart.withLine(productId, checkedQuantity(p, quantity), now);
        });
        return view(userId);
    }

    /** Removes an item. Idempotent: removing something that is not there is not an error. */
    public CartResponse remove(UUID userId, Long productId) {
        Instant now = clock.instant();
        carts.update(userId, cart -> cart.without(productId, now));
        return view(userId);
    }

    /** Empties the cart. */
    public void clear(UUID userId) {
        Instant now = clock.instant();
        carts.update(userId, cart -> new Cart(userId, List.of(), now));
    }

    /**
     * Merges a guest cart into the user's cart after login. Lenient by design: unknown or inactive
     * products are skipped and quantities are reduced to what the limits and stock allow.
     */
    public CartResponse merge(UUID userId, List<CartItemRequest> guestItems, boolean keepHighestQuantity) {
        Instant now = clock.instant();
        carts.update(userId, cart -> {
            Cart result = cart;
            for (CartItemRequest item : guestItems) {
                Product p = products.findById(item.productId()).filter(Product::active).orElse(null);
                if (p == null) {
                    continue;
                }
                int existing = result.quantityOf(p.id());
                if (existing == 0 && result.lines().size() >= maxCartLines) {
                    continue;
                }
                // Browser guest snapshots can be replayed after an interrupted login.
                int desired = keepHighestQuantity ? Math.max(existing, item.quantity()) : existing + item.quantity();
                int allowed = Math.min(desired, Math.min(maxLineQuantity, p.stock()));
                if (allowed > existing) {
                    result = result.withLine(p.id(), allowed, now);
                }
            }
            return result;
        });
        return view(userId);
    }

    // ------------------------------------------------------------------ helpers

    private Product requireActive(Long productId) {
        return products.findById(productId).filter(Product::active)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
    }

    /** Validates the wanted line quantity against the per-line cap and current stock. */
    private int checkedQuantity(Product p, int wanted) {
        if (wanted > maxLineQuantity) {
            throw new BadRequestException("You can buy at most " + maxLineQuantity + " units of one item.");
        }
        if (wanted > p.stock()) {
            throw new ConflictException(p.stock() == 0
                    ? p.name() + " is out of stock."
                    : "Only " + p.stock() + " left in stock for " + p.name() + ".");
        }
        return wanted;
    }

    private static CartResponse.Item toItem(CartLine line, Product p) {
        if (p == null) {
            return new CartResponse.Item(line.productId(), "Unavailable product", null, BigDecimal.ZERO.setScale(2),
                    line.quantity(), BigDecimal.ZERO.setScale(2), false, 0, "UNAVAILABLE");
        }
        BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(line.quantity()));
        String issue = null;
        int availableStock = p.stock();
        if (!p.active()) {
            issue = "UNAVAILABLE";
            availableStock = 0;
        } else if (p.stock() == 0) {
            issue = "OUT_OF_STOCK";
        } else if (p.stock() < line.quantity()) {
            issue = "INSUFFICIENT_STOCK";
        }
        return new CartResponse.Item(p.id(), p.name(), p.imageUrl(), p.price(), line.quantity(), lineTotal,
                issue == null, availableStock, issue);
    }
}
