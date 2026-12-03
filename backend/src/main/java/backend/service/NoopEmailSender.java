package backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Placeholder for every profile except dev: no email provider is configured yet, so nothing is sent.
 * It never logs the body (links carry secret tokens). Replace with a real {@link EmailSender} before
 * going live; until then newsletter confirmation emails cannot be delivered.
 */
@Component
@Profile("!dev | prod")
public class NoopEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(NoopEmailSender.class);

    @Override
    public void send(String to, String subject, String body) {
        log.warn("Email NOT sent (no email provider configured) subject=\"{}\"", subject);
    }
}
