package backend.service;

import backend.exception.ErrorCode;
import backend.exception.ExternalServiceException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** An unconfigured deployment must surface unavailable delivery to the caller. */
@Component
@Profile("!dev | prod")
@ConditionalOnProperty(name = "app.email.enabled", havingValue = "false", matchIfMissing = true)
public class NoopEmailSender implements EmailSender {
    @Override
    public void send(String to, String subject, String body) {
        throw new ExternalServiceException(ErrorCode.SERVICE_UNAVAILABLE, "Email delivery is unavailable.", null);
    }
}
