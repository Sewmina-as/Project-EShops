package backend.security;

import backend.observability.BusinessMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Writes security-relevant events to a dedicated {@code AUDIT} logger so they can be routed to
 * a separate file or SIEM. The correlation id from the MDC is added to every line by the log
 * pattern. Never log passwords or tokens; emails are masked.
 */
@Component
public class SecurityAuditLogger {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    private final BusinessMetrics metrics;

    public SecurityAuditLogger(BusinessMetrics metrics) {
        this.metrics = metrics;
    }

    public void registered(UUID userId, String ip) {
        audit.info("event=REGISTER userId={} ip={}", userId, ip);
    }

    public void loginSuccess(UUID userId, String ip) {
        metrics.login(true);
        audit.info("event=LOGIN_SUCCESS userId={} ip={}", userId, ip);
    }

    public void loginFailure(String email, String ip, String reason) {
        metrics.login(false);
        audit.warn("event=LOGIN_FAILURE email={} ip={} reason={}", mask(email), ip, reason);
    }

    public void accountLocked(UUID userId, String ip) {
        metrics.accountLocked();
        audit.warn("event=ACCOUNT_LOCKED userId={} ip={}", userId, ip);
    }

    public void tokenRefreshed(UUID userId, String ip) {
        audit.info("event=TOKEN_REFRESH userId={} ip={}", userId, ip);
    }

    public void refreshReuseDetected(UUID userId, String ip) {
        audit.warn("event=REFRESH_TOKEN_REUSE userId={} ip={} action=family_revoked", userId, ip);
    }

    public void refreshRejected(String ip, String reason) {
        audit.warn("event=REFRESH_REJECTED ip={} reason={}", ip, reason);
    }

    public void logout(String ip) {
        audit.info("event=LOGOUT ip={}", ip);
    }

    public void passwordChanged(UUID userId, String ip) {
        audit.info("event=PASSWORD_CHANGED userId={} ip={} action=all_sessions_revoked", userId, ip);
    }

    public void passwordChangeRejected(UUID userId, String ip) {
        audit.warn("event=PASSWORD_CHANGE_REJECTED userId={} ip={} reason=wrong_current_password", userId, ip);
    }

    public void rateLimited(String ip, String path) {
        metrics.rateLimited(path.startsWith("/api/v1/auth/") ? "auth"
                : path.startsWith("/api/v1/newsletter/") ? "newsletter" : "password");
        audit.warn("event=RATE_LIMITED ip={} path={}", ip, path);
    }

    /** "alice@example.com" -> "a***@example.com". */
    static String mask(String email) {
        if (email == null) {
            return "null";
        }
        // Strip control characters first: the value is attacker-controlled (log injection).
        email = email.replaceAll("\\p{Cntrl}", "_");
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
