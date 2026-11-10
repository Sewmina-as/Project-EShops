package backend.service;

/**
 * Sends plain-text emails. The application only depends on this interface, so a real provider
 * (SMTP, SES, SendGrid) can be added without touching the features that send mail.
 */
public interface EmailSender {

    /**
     * @param to      recipient address
     * @param subject subject line
     * @param body    plain-text body
     */
    void send(String to, String subject, String body);
}
