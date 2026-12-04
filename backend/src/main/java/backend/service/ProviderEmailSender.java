package backend.service;

import backend.exception.ErrorCode;
import backend.exception.ExternalServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/** Sends transactional mail through a verified Resend domain. Credentials and tokenized links stay server-side. */
@Component
@Profile("!dev | prod")
@ConditionalOnProperty(name = "app.email.enabled", havingValue = "true")
public class ProviderEmailSender implements EmailSender {
    private final RestClient client;
    private final String from;
    private final boolean configured;

    public ProviderEmailSender(ClientHttpRequestFactory factory,
                              @Value("${APP_EMAIL_API_KEY:}") String key,
                              @Value("${APP_EMAIL_FROM:}") String from) {
        this.from = from;
        this.configured = !key.isBlank() && !from.isBlank();
        this.client = RestClient.builder().requestFactory(factory).baseUrl("https://api.resend.com")
                .defaultHeader("Authorization", "Bearer " + key).build();
    }

    @Override
    public void send(String to, String subject, String body) {
        if (!configured) {
            throw new ExternalServiceException(ErrorCode.SERVICE_UNAVAILABLE, "Email delivery is unavailable.", null);
        }
        try {
            client.post().uri("/emails").body(Map.of("from", from, "to", List.of(to), "subject", subject,
                    "text", body)).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            // Provider responses may contain recipient details. Expose only a generic failure.
            throw new ExternalServiceException(ErrorCode.UPSTREAM_ERROR, "Email delivery failed. Please retry.", null);
        }
    }
}
