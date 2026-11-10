package backend.model;

/** State of a payment attempt, mapped from the gateway's status codes. */
public enum PaymentStatus {
    /** Checkout form issued, no notification yet. */
    INITIATED,
    /** Gateway reported the payment as pending (status code 0). */
    PENDING,
    /** Money received (status code 2). */
    SUCCESS,
    /** Payment failed (status code -2). */
    FAILED,
    /** Customer cancelled at the gateway (status code -1). */
    CANCELLED,
    /** Customer disputed the payment with their bank (status code -3). */
    CHARGEDBACK;

    /** @return true if no further normal changes are expected */
    public boolean isFinal() {
        return this == SUCCESS || this == FAILED || this == CANCELLED || this == CHARGEDBACK;
    }
}
