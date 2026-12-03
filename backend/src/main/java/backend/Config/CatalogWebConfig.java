package backend.config;

import backend.model.BannerPlacement;
import backend.repository.ProductSort;
import backend.repository.ReviewSort;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Locale;

@Configuration
public class CatalogWebConfig implements WebMvcConfigurer {

    /** Storefront query parameters historically accept lowercase and uppercase enum names. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, ProductSort.class,
                value -> ProductSort.valueOf(value.trim().toUpperCase(Locale.ROOT)));
        registry.addConverter(String.class, ReviewSort.class,
                value -> ReviewSort.valueOf(value.trim().toUpperCase(Locale.ROOT)));
        registry.addConverter(String.class, BannerPlacement.class,
                value -> BannerPlacement.valueOf(value.trim().toUpperCase(Locale.ROOT)));
    }
}
