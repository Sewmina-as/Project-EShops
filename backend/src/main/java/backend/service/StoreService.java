package backend.service;

import backend.dto.PageResponse;
import backend.dto.StoreRequest;
import backend.dto.StoreResponse;
import backend.dto.StorePublicResponse;
import backend.exception.ApiException;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ErrorCode;
import backend.exception.ResourceNotFoundException;
import backend.model.Role;
import backend.model.Store;
import backend.model.StoreStatus;
import backend.model.User;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.StoreRepository;
import backend.util.Slugs;
import backend.util.TextSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Vendor stores: application, approval and suspension.
 *
 * <p>Flow: a signed-in customer applies (store PENDING, one store per user); an administrator approves it
 * (store ACTIVE and the owner gets the VENDOR role) or rejects it. Suspending or rejecting a store removes the
 * VENDOR role, hides all of the store's products, and signs the owner out (refresh and access tokens revoked).
 * Every vendor operation additionally checks that the owner's store is ACTIVE ({@link #requireActiveStoreOf}).
 */
@Service
public class StoreService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    private final StoreRepository stores;
    private final UserService users;
    private final ProductRepository products;
    private final RefreshTokenService refreshTokens;
    private final Clock clock;

    public StoreService(StoreRepository stores, UserService users, ProductRepository products,
                        RefreshTokenService refreshTokens, Clock clock) {
        this.stores = stores;
        this.users = users;
        this.products = products;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ applicant / owner

    /** Applies for a store. The store starts PENDING and cannot sell until an administrator approves it. */
    public StoreResponse apply(UUID userId, StoreRequest request) {
        String slug = Slugs.slugify(request.name());
        if (slug.isEmpty()) {
            throw new BadRequestException("The store name must contain letters or digits.");
        }
        Instant now = clock.instant();
        Store candidate = new Store(null, slug, request.name().trim(), TextSanitizer.clean(request.description()),
                userId, StoreStatus.PENDING, now, now);
        StoreRepository.InsertResult result = stores.insert(candidate);
        switch (result.status()) {
            case OWNER_HAS_STORE -> throw new ConflictException("You have already applied for a store.");
            case SLUG_TAKEN -> throw new ConflictException(
                    "A store with a similar name already exists. Please choose another name.");
            case INSERTED -> { /* stored */ }
        }
        audit.info("event=STORE_APPLIED storeId={} ownerId={}", result.store().id(), userId);
        return StoreResponse.from(result.store());
    }

    /** @throws ResourceNotFoundException if the user has not applied for a store */
    public StoreResponse getMine(UUID userId) {
        return StoreResponse.from(requireOwnStore(userId));
    }

    /** Edits name and description. A REJECTED store becomes PENDING again (resubmission). The slug never changes. */
    public StoreResponse updateMine(UUID userId, StoreRequest request) {
        Store current = requireOwnStore(userId);
        StoreStatus status = current.status() == StoreStatus.REJECTED ? StoreStatus.PENDING : current.status();
        Store updated = current.withDetails(request.name().trim(), TextSanitizer.clean(request.description()), status,
                clock.instant());
        stores.update(updated);
        return StoreResponse.from(updated);
    }

    /**
     * The store a vendor operation acts on.
     *
     * @throws ApiException FORBIDDEN if the user has no store or it is not ACTIVE
     */
    public Store requireActiveStoreOf(UUID userId) {
        return stores.findByOwner(userId).filter(s -> s.status() == StoreStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(ErrorCode.FORBIDDEN, "You do not have an active store."));
    }

    // ------------------------------------------------------------------ public

    /** @throws ResourceNotFoundException if no ACTIVE store has this slug */
    public StorePublicResponse getPublicBySlug(String slug) {
        return stores.findBySlug(slug).filter(s -> s.status() == StoreStatus.ACTIVE).map(StorePublicResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Store", slug));
    }

    // ------------------------------------------------------------------ administrators

    public PageResponse<StoreResponse> listAll(StoreStatus status, int page, int size) {
        PageResult<Store> result = stores.search(status, page, size);
        return PageResponse.of(result.items().stream().map(StoreResponse::from).toList(), page, size,
                result.totalItems());
    }

    /**
     * Approves, rejects, suspends or reinstates a store.
     *
     * @throws ConflictException if the move is not allowed from the store's current status
     */
    @Transactional
    public StoreResponse changeStatus(UUID storeId, StoreStatus next, String note, UUID adminId) {
        Store current = stores.findById(storeId).orElseThrow(() -> new ResourceNotFoundException("Store", storeId));
        if (!current.status().canTransitionTo(next)) {
            throw new ConflictException("A store cannot move from " + current.status() + " to " + next + ".");
        }
        Instant now = clock.instant();
        Store updated = current.withStatus(next, now);
        stores.update(updated);

        User owner = users.getById(current.ownerUserId());
        if (next == StoreStatus.ACTIVE) {
            users.addRole(owner, Role.VENDOR);
        } else {
            users.removeRole(owner, Role.VENDOR);
            int hidden = products.deactivateByStore(storeId, now);
            users.revokeAccessTokens(owner);
            refreshTokens.revokeAllForUser(owner.getId());
            audit.warn("event=STORE_PRODUCTS_HIDDEN storeId={} products={}", storeId, hidden);
        }
        audit.info("event=STORE_STATUS_CHANGED storeId={} from={} to={} actor={}", storeId, current.status(), next,
                adminId);
        return StoreResponse.from(updated);
    }

    /** Creates an already approved store for the given user (used by the dev seeder). */
    public Store createApproved(User owner, String name, String description) {
        Instant now = clock.instant();
        StoreRepository.InsertResult result = stores.insert(new Store(null, Slugs.slugify(name), name, description,
                owner.getId(), StoreStatus.ACTIVE, now, now));
        if (result.status() != StoreRepository.InsertStatus.INSERTED) {
            throw new ConflictException("The store already exists.");
        }
        users.addRole(owner, Role.VENDOR);
        return result.store();
    }

    private Store requireOwnStore(UUID userId) {
        return stores.findByOwner(userId).orElseThrow(() -> new ResourceNotFoundException("Store", "of this user"));
    }
}
