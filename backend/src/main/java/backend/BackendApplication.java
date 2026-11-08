package backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the ShopKart backend.
 *
 * <p>{@link ConfigurationPropertiesScan} registers all {@code @ConfigurationProperties}
 * types (e.g. {@link backend.config.AppProperties}) so configuration is bound and
 * validated at startup - a misconfigured app fails fast instead of at first request.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
