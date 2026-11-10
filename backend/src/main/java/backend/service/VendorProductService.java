package backend.service;

import backend.dto.AdminProductResponse;
import backend.dto.PageResponse;
import backend.dto.ProductRequest;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Product management for vendors. Every call first resolves the caller's ACTIVE store and then works only on
 * that store's products; a product of another seller is indistinguishable from a missing one.
 */
@Service
public class VendorProductService {

    private final StoreService stores;
    private final ProductService products;

    public VendorProductService(StoreService stores, ProductService products) {
        this.stores = stores;
        this.products = products;
    }

    public PageResponse<AdminProductResponse> list(UUID userId, CatalogQuery query, Boolean active) {
        return products.searchForStore(stores.requireActiveStoreOf(userId).id(), query, active);
    }

    public AdminProductResponse get(UUID userId, Long productId) {
        return products.getForStore(stores.requireActiveStoreOf(userId).id(), productId);
    }

    public AdminProductResponse create(UUID userId, ProductRequest request) {
        return products.createForStore(stores.requireActiveStoreOf(userId).id(), request);
    }

    public AdminProductResponse update(UUID userId, Long productId, ProductRequest request) {
        return products.updateForStore(stores.requireActiveStoreOf(userId).id(), productId, request);
    }

    public void deactivate(UUID userId, Long productId) {
        products.deactivateForStore(stores.requireActiveStoreOf(userId).id(), productId);
    }
}
