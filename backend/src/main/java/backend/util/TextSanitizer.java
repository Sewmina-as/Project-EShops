package backend.util;

/** Cleans user-supplied free text before it is stored. */
public final class TextSanitizer {

    private TextSanitizer() {
    }

    /**
     * Removes control characters (except newline and tab) and trims. Returns null for null or blank input.
     * This is hygiene, not XSS protection: the storefront must still render the text as escaped plain text.
     */
    public static String clean(String input) {
        if (input == null) {
            return null;
        }
        String cleaned = input.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }
}
