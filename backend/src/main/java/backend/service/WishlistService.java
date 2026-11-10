package backend.service;

import backend.dto.ProductResponse;
import backend.dto.WishlistItemResponse;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Product;
import backend.model.WishlistItem;
import backend.repository.ProductRepository;
import backend.repository.WishlistRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A user's saved products. Capped at {@value #MAX_ITEMS} items. Inactive products are hidden from the list. */
@Service
public class WishlistService {

    static final int MAX_ITEMS = 200;

    private final WishlistRepository wishlist;
    private final ProductRepository products;
    private final ProductService productService;
    private final Clock clock;

    public WishlistService(WishlistRepository wishlist, ProductRepository products, ProductService productService,
                           Clock clock) {
        this.wishlist = wishlist;
        this.products = products;
        this.productService = productService;
        this.clock = clock;
    }

    /** Saved products, most recently added first. */
    public List<WishlistItemResponse> list(UUID userId) {
        List<WishlistItem> items = wishlist.list(userId);
        Map<Long, ProductResponse> byId = productService
                .getPublicByIds(items.stream().map(WishlistItem::productId).toList()).stream()
                .collect(Collectors.toMap(ProductResponse::id, Function.identity()));
        return items.stream().filter(i -> byId.containsKey(i.productId()))
                .map(i -> new WishlistItemResponse(i.addedAt(), byId.get(i.productId()))).toList();
    }

    /** Adds a product. Idempotent: adding an item that is already saved is not an error. */
    public void add(UUID userId, Long productId) {
        products.findById(productId).filter(Product::active)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
        if (wishlist.add(userId, productId, clock.instant(), MAX_ITEMS) == WishlistRepository.AddResult.FULL) {
            throw new ConflictException("Your wishlist can hold at most " + MAX_ITEMS + " items.");
        }
    }

    /** Removes a product. Idempotent. */
    public void remove(UUID userId, Long productId) {
        wishlist.remove(userId, productId);
    }
}
