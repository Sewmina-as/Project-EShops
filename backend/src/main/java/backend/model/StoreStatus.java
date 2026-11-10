package backend.model;

/**
 * Life cycle of a vendor store.
 *
 * <pre>
 * PENDING --approve--> ACTIVE <--reinstate-- SUSPENDED
 *    |                   |                      ^
 *    +--reject--> REJECTED   +------suspend-----+
 * </pre>
 * Only ACTIVE stores can sell. A REJECTED store may be edited by its owner (which resubmits it as PENDING)
 * or approved directly by an administrator.
 */
public enum StoreStatus {
    PENDING,
    ACTIVE,
    SUSPENDED,
    REJECTED;

    /** @return true if an administrator may move a store from this status to {@code next} */
    public boolean canTransitionTo(StoreStatus next) {
        return switch (this) {
            case PENDING -> next == ACTIVE || next == REJECTED;
            case ACTIVE -> next == SUSPENDED;
            case SUSPENDED -> next == ACTIVE;
            case REJECTED -> next == ACTIVE;
        };
    }
}
