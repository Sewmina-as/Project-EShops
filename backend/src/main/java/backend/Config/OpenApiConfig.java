package backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI (Swagger) metadata. The UI is at {@code /swagger-ui.html} in the dev profile
 * and disabled in prod (see application-prod.yml). Phase 2 adds the JWT security scheme here.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI shopKartOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ShopKart API")
                .description("REST API for the ShopKart e-commerce storefront")
                .version("v1"));
    }
}
