package backend.controller;

import org.springframework.http.CacheControl;

import java.time.Duration;

/**
 * Cache-Control policies for public, read-only catalog responses.
 *
 * <p>Spring Security adds "no-store" to every response by default; setting the header explicitly
 * on a response overrides that, which lets browsers and CDNs cache catalog data briefly.
 * Trade-off: admin changes can take up to this long to appear on the storefront.
 * Never use these for authenticated or per-user responses.
 */
final class CachePolicies {

    /** Products and banners: 60 seconds. */
    static final CacheControl CATALOG = CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic();

    /** Categories change rarely: 5 minutes. */
    static final CacheControl CATEGORIES = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private CachePolicies() {
    }
}
