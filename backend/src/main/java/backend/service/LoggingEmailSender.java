package backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * <b>DEV PROFILE ONLY.</b> "Sends" email by writing it to the log so confirmation links can be copied
 * from the console. It logs the full body (including links with secret tokens), which is why it must
 * never be active in production.
 */
@Component
@Profile("dev & !prod")
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(String to, String subject, String body) {
        log.info("DEV EMAIL to={} subject=\"{}\"\n{}", to, subject, body);
    }
}
