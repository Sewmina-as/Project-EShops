package backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;

/**
 * Provides the request factory with mandatory connect/read timeouts for outbound HTTP calls.
 *
 * <p>No outbound call may ever run without a timeout: a hung upstream (payment gateway,
 * recommendation service) would otherwise tie up request threads and take the whole API down.
 * Every client must be built with this factory:
 * <pre>{@code RestClient.builder().requestFactory(outboundRequestFactory).build()}</pre>
 * Timeout failures surface as {@code ResourceAccessException} and are mapped to 504 by
 * {@code GlobalExceptionHandler}.
 *
 * <p>Uses only Spring Framework classes (no Boot customizer API) so it is stable across Boot upgrades.
 */
@Configuration
public class HttpClientConfig {

    @Bean
    public ClientHttpRequestFactory outboundRequestFactory(AppProperties props) {
        AppProperties.HttpClient timeouts = props.httpClient();

        HttpClient jdkClient = HttpClient.newBuilder()
                .connectTimeout(timeouts.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdkClient);
        factory.setReadTimeout(timeouts.readTimeout());
        return factory;
    }
}
