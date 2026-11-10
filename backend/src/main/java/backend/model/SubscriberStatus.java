package backend.model;

/** Newsletter subscription state (double opt-in). */
public enum SubscriberStatus {
    /** Signed up but has not confirmed the email address yet; receives nothing. */
    PENDING,
    /** Confirmed; may receive newsletters. */
    CONFIRMED,
    /** Opted out; may sign up again (with a new confirmation). */
    UNSUBSCRIBED
}
