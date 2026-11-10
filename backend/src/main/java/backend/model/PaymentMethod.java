package backend.model;

/** How the customer intends to pay. */
public enum PaymentMethod {
    /** Pay the courier on delivery; the order is confirmed immediately. */
    CASH_ON_DELIVERY,
    /** Pay online (PayHere, Phase 5); the order waits in PENDING_PAYMENT until paid. */
    ONLINE
}
