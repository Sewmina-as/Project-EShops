package backend.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Unit tests of the CORS safety rule: credentials and wildcard origins must never be combined. */
class CorsConfigTest {

    private static AppProperties propsWith(List<String> origins, boolean credentials) {
        AppProperties props = mock(AppProperties.class);
        when(props.cors()).thenReturn(new AppProperties.Cors(origins, List.of("GET"), List.of("Content-Type"),
                List.of(), credentials, Duration.ofHours(1)));
        return props;
    }

    @Test
    void wildcardWithCredentialsFailsAtStartup() {
        assertThatThrownBy(() -> new CorsConfig().corsConfigurationSource(propsWith(List.of("*"), true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("wildcard");
    }

    @Test
    void exactOriginsWithCredentialsAreFine() {
        assertThat(new CorsConfig().corsConfigurationSource(propsWith(List.of("https://shop.example.com"), true)))
                .isNotNull();
    }
}
