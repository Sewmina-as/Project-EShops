package backend.dto;

/**
 * Shared regular expressions for request validation.
 *
 * <p>URLs that admins store are later rendered by the storefront, so they are restricted to
 * https or site-relative values. This blocks {@code javascript:} / {@code data:} URLs (stored XSS)
 * and protocol-relative {@code //host} links (open redirect).
 */
public final class ValidationPatterns {

    /** https URL or site-relative path, no whitespace, max 500 chars. */
    public static final String IMAGE_URL = "^(https://|/(?!/))[^\\s]{1,500}$";

    /** Site-relative path only (e.g. {@code /category/fashion}); no scheme, no {@code //}. */
    public static final String SAFE_LINK = "^/(?!/)[^\\s]{0,500}$";

    /** Hex colour like {@code #FDF2E9}. */
    public static final String HEX_COLOR = "^#[0-9a-fA-F]{6}$";

    /** Lower-case slug. */
    public static final String SLUG = "^[a-z0-9]+(-[a-z0-9]+)*$";

    private ValidationPatterns() {
    }
}
